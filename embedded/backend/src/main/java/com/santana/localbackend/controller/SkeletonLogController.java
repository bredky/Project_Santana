package com.santana.localbackend.controller;

import com.santana.localbackend.model.SkeletonLog;
import com.santana.localbackend.service.SkeletonLogService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller for the on-device audit log.
 *
 * <p>Exposes endpoints under {@code /api/skeleton/logs} that the dashboard's
 * Logs tab reads and that {@link com.santana.localbackend.controller.TuningController}
 * writes to whenever a tuning session starts or stops. New rows are picked
 * up on the next pass of {@link com.santana.localbackend.service.LogSyncScheduler}
 * and replicated to the remote cloud backend.</p>
 */
@RestController
@RequestMapping("/api/skeleton/logs")
public class SkeletonLogController {

    private final SkeletonLogService service;

    /**
     * @param service service that owns log persistence
     */
    public SkeletonLogController(SkeletonLogService service) {
        this.service = service;
    }

    /**
     * Persist a new log entry against a given device id.
     *
     * @param request body carrying the device id and free-form message
     * @return {@code 201 Created} with the saved {@link SkeletonLog}
     */
    @PostMapping
    public ResponseEntity<SkeletonLog> createLog(@RequestBody LogRequest request) {
        SkeletonLog saved = service.createLog(request.deviceId(), request.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    /**
     * Return every log entry on this device, oldest first.
     *
     * <p>The dashboard reads this on each refresh of the Logs tab, so it is
     * intentionally unpaginated — a single Pi only ever accumulates a small
     * number of rows between cloud syncs.</p>
     *
     * @return all locally-stored {@link SkeletonLog} rows
     */
    @GetMapping
    public List<SkeletonLog> getAllLogs() {
        return service.getAllLogs();
    }
}
