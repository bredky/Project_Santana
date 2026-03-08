package com.santana.localbackend.service;

import com.santana.localbackend.model.SkeletonLog;
import com.santana.localbackend.repository.SkeletonLogRepository;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class SkeletonLogService {

    private final SkeletonLogRepository repository;

    public SkeletonLogService(SkeletonLogRepository repository) {
        this.repository = repository;
    }

    public SkeletonLog createLog(String deviceId, String message) {
        SkeletonLog log = new SkeletonLog(deviceId, message);
        return repository.save(log);
    }

    public List<SkeletonLog> getAllLogs() {
        return repository.findAll();
    }
}
