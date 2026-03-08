package com.santana.demolocal.service;

import com.santana.demolocal.model.SkeletonLog;
import com.santana.demolocal.repository.SkeletonLogRepository;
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
