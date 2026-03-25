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

@ExtendWith(MockitoExtension.class)
class LogSyncSchedulerTest {

    @Mock
    private SkeletonLogRepository repo;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private LogSyncScheduler scheduler;

    /**
     * Tests syncing a yet unsynced log, remote server
     * repsonds with HTTP 200 ok.
     * 
     * Expect log is synced, timestamp is set, repository saved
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
     * Tests log exists but server returns 500
     * 
     * Expect remain unsynced.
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
     * remote call throws an exception
     * 
     * Expect that exception is internally handled, log unsynced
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
     * There are no unsynced logs
     * 
     * Expect scheduler performs no work, 
     */
    @Test
    void syncUnsyncedLogs_noUnsyncedLogs_doesNothing() {
        when(repo.findBySyncedFalse()).thenReturn(Collections.emptyList());

        scheduler.syncUnsyncedLogs();

        verify(repo, never()).save(any());
    }
}