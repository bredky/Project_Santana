package com.santana.localbackend.service;

import com.santana.localbackend.model.SkeletonLog;
import com.santana.localbackend.repository.SkeletonLogRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Service layer for the on-device audit log.
 *
 * <p>Thin wrapper over {@link SkeletonLogRepository} — the local backend has
 * no business rules for log creation beyond persisting the row. The
 * {@link com.santana.localbackend.service.LogSyncScheduler scheduler} reads
 * unsynced rows directly via the repository, so this service intentionally
 * stays minimal.</p>
 */
@Service
public class SkeletonLogService {

    private final SkeletonLogRepository repository;

    /**
     * @param repository repository used for persisting log entries
     */
    public SkeletonLogService(SkeletonLogRepository repository) {
        this.repository = repository;
    }

    /**
     * Persist a new {@link SkeletonLog} for the given device.
     *
     * @param deviceId originating device id (typically {@code "pi-001"})
     * @param message  free-form audit message body
     * @return the saved entity, populated with id and {@code createdAt}
     */
    public SkeletonLog createLog(String deviceId, String message) {
        SkeletonLog log = new SkeletonLog(deviceId, message);
        return repository.save(log);
    }

    /**
     * Return every log row stored on this device.
     *
     * @return all rows from the {@code skeleton_log} table
     */
    public List<SkeletonLog> getAllLogs() {
        return repository.findAll();
    }
}
