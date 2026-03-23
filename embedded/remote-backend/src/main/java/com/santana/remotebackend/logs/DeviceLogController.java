package com.santana.remotebackend.logs;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
//rest api entry point for device logs 
@RestController
@RequestMapping("/api/logs")
public class DeviceLogController {

    private final DeviceLogRepository repo;

    public DeviceLogController(DeviceLogRepository repo) {
        this.repo = repo;
    }
    //endpoint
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
