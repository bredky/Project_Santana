package com.santana.demolocal;

import com.santana.demolocal.model.SkeletonLog;
import com.santana.demolocal.repository.SkeletonLogRepository;
import com.santana.demolocal.service.SkeletonLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link SkeletonLogService} using Mockito (no Spring context).
 */
@ExtendWith(MockitoExtension.class)
class SkeletonLogServiceTest {

    @Mock
    private SkeletonLogRepository repository;

    @InjectMocks
    private SkeletonLogService service;

    @Test
    void createLog_persistsToDatabase() {
        SkeletonLog expected = new SkeletonLog("pi-001", "Test message");
        expected.setId(1L);
        when(repository.save(any(SkeletonLog.class))).thenReturn(expected);

        SkeletonLog saved = service.createLog("pi-001", "Test message");

        assertNotNull(saved.getId());
        assertEquals("pi-001", saved.getDeviceId());
        assertEquals("Test message", saved.getMessage());
        verify(repository).save(any(SkeletonLog.class));
    }

    @Test
    void createLog_defaultsSyncedToFalse() {
        SkeletonLog expected = new SkeletonLog("pi-001", "Sync test");
        expected.setId(2L);
        when(repository.save(any(SkeletonLog.class))).thenReturn(expected);

        SkeletonLog saved = service.createLog("pi-001", "Sync test");
        assertFalse(saved.getSynced());
    }

    @Test
    void getAllLogs_returnsEmptyListInitially() {
        when(repository.findAll()).thenReturn(Collections.emptyList());

        List<SkeletonLog> logs = service.getAllLogs();
        assertTrue(logs.isEmpty());
    }

    @Test
    void getAllLogs_returnsAllPersistedLogs() {
        SkeletonLog log1 = new SkeletonLog("pi-001", "Log 1");
        SkeletonLog log2 = new SkeletonLog("pi-001", "Log 2");
        SkeletonLog log3 = new SkeletonLog("pi-002", "Log 3");
        when(repository.findAll()).thenReturn(List.of(log1, log2, log3));

        List<SkeletonLog> logs = service.getAllLogs();
        assertEquals(3, logs.size());
    }

    @Test
    void createLog_assignsGeneratedId() {
        SkeletonLog first = new SkeletonLog("pi-001", "First");
        first.setId(1L);
        SkeletonLog second = new SkeletonLog("pi-001", "Second");
        second.setId(2L);

        when(repository.save(any(SkeletonLog.class)))
                .thenReturn(first)
                .thenReturn(second);

        SkeletonLog savedFirst = service.createLog("pi-001", "First");
        SkeletonLog savedSecond = service.createLog("pi-001", "Second");

        assertNotNull(savedFirst.getId());
        assertNotNull(savedSecond.getId());
        assertNotEquals(savedFirst.getId(), savedSecond.getId());
    }

    @Test
    void createLog_withDifferentDeviceIds_persistsCorrectly() {
        SkeletonLog d1 = new SkeletonLog("pi-001", "Device 1 log");
        SkeletonLog d2 = new SkeletonLog("pi-002", "Device 2 log");
        when(repository.findAll()).thenReturn(List.of(d1, d2));

        List<SkeletonLog> logs = service.getAllLogs();
        assertEquals(2, logs.size());

        long deviceOneCount = logs.stream()
                .filter(l -> "pi-001".equals(l.getDeviceId()))
                .count();
        assertEquals(1, deviceOneCount);
    }

    @Test
    void createLog_withLongMessage_persistsCorrectly() {
        String longMessage = "A".repeat(500);
        SkeletonLog expected = new SkeletonLog("pi-001", longMessage);
        expected.setId(3L);
        when(repository.save(any(SkeletonLog.class))).thenReturn(expected);

        SkeletonLog saved = service.createLog("pi-001", longMessage);
        assertEquals(longMessage, saved.getMessage());
    }
}
