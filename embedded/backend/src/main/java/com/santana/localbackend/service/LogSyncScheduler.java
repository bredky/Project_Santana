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

@Service
public class LogSyncScheduler {

    private final SkeletonLogRepository repo;
    private final RestTemplate restTemplate;

    @Value("${remote.base-url}")
    private String remoteBaseUrl;

    public LogSyncScheduler(SkeletonLogRepository repo, RestTemplate restTemplate) {
        this.repo = repo;
        this.restTemplate = restTemplate;
    }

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

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
