package com.santana.remotebackend.logs;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * JPA entity representing a device log entry stored in the remote cloud database.
 *
 * <p>Each record captures a single log message from an edge device (e.g., the Raspberry Pi),
 * along with metadata about when it was created and whether it has been acknowledged as synced.
 * Records are written by {@link DeviceLogController} when the local backend pushes unsynced logs
 * every 30 seconds via {@code LogSyncScheduler}.</p>
 *
 * <p>Maps to the {@code device_log} table defined in {@code init.remote.sql}.</p>
 */
@Entity
@Table(name = "device_log")
public class DeviceLog {

    /** Primary key, auto-incremented by the database. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifier of the originating device (e.g., {@code "pi-001"}). Max 64 characters. */
    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    /** The log message content. Stored as a LOB to support arbitrarily long text. */
    @Lob
    @Column(nullable = false)
    private String message;

    /** Whether this log has been acknowledged as synced. Defaults to {@code false} on creation. */
    @Column(nullable = false)
    private Boolean synced = false;

    /**
     * Timestamp set automatically by the database on insert ({@code DEFAULT CURRENT_TIMESTAMP}).
     * Not writable by the application.
     */
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Timestamp of when this log was marked as synced. Null until syncing is confirmed. */
    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    /** Required no-arg constructor for JPA. */
    public DeviceLog() {}

    /**
     * Constructs a new unsynced log entry for the given device.
     *
     * @param deviceId the identifier of the originating device
     * @param message  the log message content
     */
    public DeviceLog(String deviceId, String message) {
        this.deviceId = deviceId;
        this.message = message;
        this.synced = false;
    }

    /**
     * Returns the auto-generated primary key.
     *
     * @return the log entry ID
     */
    public Long getId() { return id; }

    /**
     * Returns the device identifier.
     *
     * @return the device ID string
     */
    public String getDeviceId() { return deviceId; }

    /**
     * Sets the device identifier.
     *
     * @param deviceId the device ID string
     */
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    /**
     * Returns the log message.
     *
     * @return the message content
     */
    public String getMessage() { return message; }

    /**
     * Sets the log message.
     *
     * @param message the message content
     */
    public void setMessage(String message) { this.message = message; }

    /**
     * Returns whether this log has been synced.
     *
     * @return {@code true} if synced, {@code false} otherwise
     */
    public Boolean getSynced() { return synced; }

    /**
     * Sets the synced status of this log entry.
     *
     * @param synced {@code true} to mark as synced
     */
    public void setSynced(Boolean synced) { this.synced = synced; }

    /**
     * Returns the timestamp when this record was created (set by the database).
     *
     * @return the creation timestamp
     */
    public LocalDateTime getCreatedAt() { return createdAt; }

    /**
     * Returns the timestamp when this log was marked as synced.
     *
     * @return the sync timestamp, or {@code null} if not yet synced
     */
    public LocalDateTime getSyncedAt() { return syncedAt; }

    /**
     * Sets the timestamp when this log was marked as synced.
     *
     * @param syncedAt the sync timestamp
     */
    public void setSyncedAt(LocalDateTime syncedAt) { this.syncedAt = syncedAt; }
}
