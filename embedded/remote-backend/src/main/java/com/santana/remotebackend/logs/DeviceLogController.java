package com.santana.remotebackend.logs;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for receiving device log entries from edge devices.
 *
 * <p>Exposes the {@code /api/logs} endpoint group. The primary consumer is the local backend's
 * {@code LogSyncScheduler}, which calls {@code POST /api/logs/sync} every 30 seconds to push
 * unsynced {@code SkeletonLog} entries up to this remote cloud service.</p>
 */
@RestController
@RequestMapping("/api/logs")
public class DeviceLogController {

    private final DeviceLogRepository repo;

    /**
     * Constructs the controller with the given repository.
     *
     * @param repo the JPA repository used to persist incoming log entries
     */
    public DeviceLogController(DeviceLogRepository repo) {
        this.repo = repo;
    }

    /**
     * Accepts a log entry from an edge device and persists it to the remote database.
     *
     * <p>Validates that both {@code deviceId} and {@code message} are present and non-blank.
     * Returns {@code 400 Bad Request} if either field is missing, or {@code 200 OK} with the
     * saved {@link DeviceLog} on success.</p>
     *
     * @param req the sync request payload containing {@code deviceId} and {@code message}
     * @return {@code 200 OK} with the persisted log, or {@code 400 Bad Request} on validation failure
     */
    @PostMapping("/sync")
    public ResponseEntity<DeviceLog> sync(@RequestBody DeviceLogSyncRequest req) {

        if (req.getDeviceId() == null || req.getDeviceId().isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (req.getMessage() == null || req.getMessage().isBlank()) {
            return ResponseEntity.badRequest().build();
        }

        DeviceLog saved = repo.save(new DeviceLog(req.getDeviceId(), req.getMessage()));
        return ResponseEntity.ok(saved);
    }
}
