package com.santana.localbackend.service;

import com.santana.localbackend.model.SkeletonLog;
import com.santana.localbackend.repository.SkeletonLogRepository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * Scheduled service that syncs unsynced local log entries to the remote cloud backend.
 *
 * <p>Runs every 30 seconds via Spring's {@code @Scheduled} mechanism. On each execution it:
 * <ol>
 *   <li>Queries the local {@code skeleton_log} table for all entries where {@code synced = false}.</li>
 *   <li>POSTs each entry to the remote backend's {@code POST /api/logs/sync} endpoint.</li>
 *   <li>Marks each successfully synced entry as {@code synced = true} and records the timestamp.</li>
 * </ol>
 *
 * <p>If the remote backend is unreachable, the log entry is left as unsynced and retried on the
 * next scheduled run. This gives the system an offline-first, eventual-consistency guarantee.</p>
 *
 * <p>The remote base URL is configured via the {@code remote.base-url} property in
 * {@code application.properties}.</p>
 */
@Service
public class LogSyncScheduler {

    private final SkeletonLogRepository repo;
    private final RestTemplate restTemplate;

    /** Base URL of the remote cloud backend (e.g., {@code http://remote-host:8080}). */
    @Value("${remote.base-url}")
    private String remoteBaseUrl;

    /**
     * Constructs the scheduler with its required dependencies.
     *
     * @param repo         repository for reading and updating local {@link SkeletonLog} entries
     * @param restTemplate HTTP client used to POST logs to the remote backend
     */
    public LogSyncScheduler(SkeletonLogRepository repo, RestTemplate restTemplate) {
        this.repo = repo;
        this.restTemplate = restTemplate;
    }

    /**
     * Finds all unsynced local log entries and pushes them to the remote backend.
     *
     * <p>Runs automatically every 30 seconds. Each log is POSTed individually; on a successful
     * 2xx response the local record is updated with {@code synced = true} and the current timestamp.
     * Failures are silently skipped — the entry will be retried on the next invocation.</p>
     */
    @Scheduled(fixedRate = 30_000)
    public void syncUnsyncedLogs() {
        List<SkeletonLog> unsynced = repo.findBySyncedFalse();
        System.out.println("Scheduler running... found " + unsynced.size());

        for (SkeletonLog log : unsynced) {
            boolean ok = postToRemote(log);
            if (ok) {
                log.setSynced(true);
                log.setSyncedAt(Timestamp.from(Instant.now()));
                repo.save(log);
            }
        }
    }

    /**
     * POSTs a single log entry to the remote backend's sync endpoint.
     *
     * <p>Constructs the JSON payload manually and sends it with {@code Content-Type: application/json}.
     * Returns {@code true} if the remote responds with a 2xx status code, {@code false} on any
     * network error or non-2xx response.</p>
     *
     * @param log the local log entry to send
     * @return {@code true} if the remote accepted the log, {@code false} otherwise
     */
    private boolean postToRemote(SkeletonLog log) {
        String url = remoteBaseUrl + "/api/logs/sync";

        String body = """
            {"deviceId":"%s","message":"%s"}
            """.formatted(escapeJson(log.getDeviceId()), escapeJson(log.getMessage()));

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<String> entity = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<String> resp = restTemplate.postForEntity(url, entity, String.class);
            return resp.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Escapes special characters in a string for safe embedding in a JSON string literal.
     *
     * <p>Handles backslashes and double-quotes — the two characters that would break a manually
     * constructed JSON string.</p>
     *
     * @param s the raw string to escape
     * @return the escaped string, or an empty string if {@code s} is {@code null}
     */
    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
