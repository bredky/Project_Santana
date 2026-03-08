package com.santana.localbackend.repository;

import com.santana.localbackend.model.SkeletonLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SkeletonLogRepository extends JpaRepository<SkeletonLog, Long> {
    List<SkeletonLog> findBySyncedFalse();
}
