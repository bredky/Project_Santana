package com.santana.remotebackend.device;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "device_info")
public class DeviceInfo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String hostname;

    @Column(nullable = false, length = 45)
    private String ip;

    @Column(nullable = false)
    private Integer port = 8081;

    @Column(name = "registered_at")
    private LocalDateTime registeredAt;

    public DeviceInfo() {}

    public DeviceInfo(String hostname, String ip, Integer port) {
        this.hostname = hostname;
        this.ip = ip;
        this.port = port;
    }

    @PrePersist
    @PreUpdate
    void touchRegisteredAt() {
        this.registeredAt = LocalDateTime.now();
    }

    public Long getId() { return id; }

    public String getHostname() { return hostname; }
    public void setHostname(String hostname) { this.hostname = hostname; }

    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }

    public Integer getPort() { return port; }
    public void setPort(Integer port) { this.port = port; }

    public LocalDateTime getRegisteredAt() { return registeredAt; }
}

