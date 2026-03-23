package com.santana.remotebackend.logs;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "device_log")
public class DeviceLog {
    
    //primary key, auto-increment
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, length = 64)
    private String deviceId;

    @Lob
    @Column(nullable = false)
    private String message;

    @Column(nullable = false)
    private Boolean synced = false;

    // DB sets this automatically (DEFAULT CURRENT_TIMESTAMP)
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "synced_at")
    private LocalDateTime syncedAt;

    public DeviceLog() {}

    public DeviceLog(String deviceId, String message) {
        this.deviceId = deviceId;
        this.message = message;
        this.synced = false;
    }

    public Long getId() { return id; }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public Boolean getSynced() { return synced; }
    public void setSynced(Boolean synced) { this.synced = synced; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getSyncedAt() { return syncedAt; }
    public void setSyncedAt(LocalDateTime syncedAt) { this.syncedAt = syncedAt; }
}
