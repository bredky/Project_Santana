package com.santana.localbackend.repository;

import com.santana.localbackend.model.SkeletonLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link SkeletonLog} entries on the device.
 *
 * <p>Inherits standard CRUD operations from {@link JpaRepository}. The single
 * derived query below powers {@link com.santana.localbackend.service.LogSyncScheduler},
 * which polls for unsynced rows on a 30-second cadence and replicates them
 * to the remote backend.</p>
 */
@Repository
public interface SkeletonLogRepository extends JpaRepository<SkeletonLog, Long> {

    /**
     * Return every log row that has not yet been replicated upstream.
     *
     * @return rows where {@code synced = false}
     */
    List<SkeletonLog> findBySyncedFalse();
}
