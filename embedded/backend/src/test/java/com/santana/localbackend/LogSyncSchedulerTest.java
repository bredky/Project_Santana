package com.santana.localbackend;

import com.santana.localbackend.model.SkeletonLog;
import com.santana.localbackend.repository.SkeletonLogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;
import com.santana.localbackend.service.LogSyncScheduler;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link LogSyncScheduler}.
 *
 * <p>Uses Mockito to isolate the scheduler from both the database ({@link SkeletonLogRepository})
 * and the HTTP client ({@link RestTemplate}), allowing each sync scenario to be tested without
 * any real network or database connections.</p>
 *
 * <p>Covers four distinct branches of {@code syncUnsyncedLogs()}:
 * <ul>
 *   <li>Remote returns 2xx → log is marked synced and saved</li>
 *   <li>Remote returns non-2xx → log is left unsynced</li>
 *   <li>Remote throws an exception → log is left unsynced</li>
 *   <li>No unsynced logs exist → repository save is never called</li>
 * </ul>
 * </p>
 */
@ExtendWith(MockitoExtension.class)
class LogSyncSchedulerTest {

    /** Mocked repository — provides unsynced logs and verifies save calls. */
    @Mock
    private SkeletonLogRepository repo;

    /** Mocked HTTP client — simulates remote backend responses. */
    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private LogSyncScheduler scheduler;

    /**
     * When the remote backend returns {@code 200 OK}, the log entry should be marked
     * {@code synced = true}, given a {@code syncedAt} timestamp, and saved to the repository.
     */
    @Test
    void syncUnsyncedLogs_successResponse_marksLogSynced() {
        SkeletonLog log = new SkeletonLog("pi-001", "hello");
        log.setId(1L);
        log.setSynced(false);

        when(repo.findBySyncedFalse()).thenReturn(List.of(log));
        when(restTemplate.postForEntity(any(String.class), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>(HttpStatus.OK));

        scheduler.syncUnsyncedLogs();

        verify(repo).save(log);
        assert log.getSynced();
        assert log.getSyncedAt() != null;
    }

    /**
     * When the remote backend returns a non-2xx status (e.g., {@code 500}), the log entry
     * should remain unsynced and the repository {@code save} should not be called.
     */
    @Test
    void syncUnsyncedLogs_failureResponse_leavesLogUnsynced() {
        SkeletonLog log = new SkeletonLog("pi-001", "hello");
        log.setId(1L);
        log.setSynced(false);

        when(repo.findBySyncedFalse()).thenReturn(List.of(log));
        when(restTemplate.postForEntity(any(String.class), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR));

        scheduler.syncUnsyncedLogs();

        verify(repo, never()).save(any());
        assert !log.getSynced();
    }

    /**
     * When the remote backend is unreachable and throws an exception, the scheduler should
     * silently swallow it, leave the log unsynced, and not attempt to save it.
     * The log will be retried on the next scheduled run.
     */
    @Test
    void syncUnsyncedLogs_remoteThrowsException_leavesLogUnsynced() {
        SkeletonLog log = new SkeletonLog("pi-001", "hello");
        log.setId(1L);
        log.setSynced(false);

        when(repo.findBySyncedFalse()).thenReturn(List.of(log));
        when(restTemplate.postForEntity(any(String.class), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RuntimeException("connection refused"));

        scheduler.syncUnsyncedLogs();

        verify(repo, never()).save(any());
        assert !log.getSynced();
    }

    /**
     * When there are no unsynced logs, the scheduler should complete without making
     * any HTTP calls or repository save calls.
     */
    @Test
    void syncUnsyncedLogs_noUnsyncedLogs_doesNothing() {
        when(repo.findBySyncedFalse()).thenReturn(Collections.emptyList());

        scheduler.syncUnsyncedLogs();

        verify(repo, never()).save(any());
    }
}