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

@RestController
@RequestMapping("/api/skeleton/logs")
public class SkeletonLogController {

    private final SkeletonLogService service;

    public SkeletonLogController(SkeletonLogService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<SkeletonLog> createLog(@RequestBody LogRequest request) {
        SkeletonLog saved = service.createLog(request.deviceId(), request.message());
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping
    public List<SkeletonLog> getAllLogs() {
        return service.getAllLogs();
    }
}
