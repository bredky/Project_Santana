package com.santana.localbackend.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.sql.Timestamp;

/**
 * JPA entity for the on-device audit log.
 *
 * <p>Maps to the {@code skeleton_log} table in the local MySQL container.
 * Every tuning event the dashboard creates flows through this table —
 * {@link com.santana.localbackend.service.LogSyncScheduler} then pushes
 * unsynced rows up to the remote cloud backend on a 30-second cadence.</p>
 *
 * <p>{@code createdAt} is populated by MySQL via {@code DEFAULT
 * CURRENT_TIMESTAMP}, so the application never sets it directly.
 * {@code syncedAt} is filled in by the scheduler once the row has been
 * successfully replicated upstream.</p>
 */
@Entity
@Table(name = "skeleton_log")
public class SkeletonLog {

    /** Auto-incremented primary key. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Stable device identifier (e.g. {@code "pi-001"} on the production unit). */
    @Column(name = "device_id", nullable = false)
    private String deviceId;

    /** Free-form, single-line audit message. */
    @Column(nullable = false)
    private String message;

    /** {@code false} until the row has been replicated to the remote backend. */
    private Boolean synced = false;

    /** Set by the database on insert; the application treats this as read-only. */
    @Column(name = "created_at", insertable = false, updatable = false)
    private Timestamp createdAt;

    /** Set by {@link com.santana.localbackend.service.LogSyncScheduler} once replication succeeds. */
    @Column(name = "synced_at")
    private Timestamp syncedAt;

    /** Required no-arg constructor for JPA; callers should use the public constructor. */
    protected SkeletonLog() {}

    /**
     * Create a new, unsynced log entry.
     *
     * @param deviceId originating device id
     * @param message  human-readable message body
     */
    public SkeletonLog(String deviceId, String message) {
        this.deviceId = deviceId;
        this.message = message;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public Boolean getSynced() { return synced; }
    public void setSynced(Boolean synced) { this.synced = synced; }
    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    public Timestamp getSyncedAt() { return syncedAt; }
    public void setSyncedAt(Timestamp syncedAt) { this.syncedAt = syncedAt; }
}
