package com.santana.remotebackend.logs;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Spring Data JPA repository for {@link DeviceLog} entities.
 *
 * <p>Provides standard CRUD operations (save, find, delete, etc.) against the remote
 * {@code device_log} table. Used by {@link DeviceLogController} to persist incoming
 * log entries synced from edge devices.</p>
 */
public interface DeviceLogRepository extends JpaRepository<DeviceLog, Long> {}
