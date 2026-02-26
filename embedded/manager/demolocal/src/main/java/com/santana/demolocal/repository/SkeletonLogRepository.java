package com.santana.demolocal.repository;

import com.santana.demolocal.model.SkeletonLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SkeletonLogRepository extends JpaRepository<SkeletonLog, Long> {}
