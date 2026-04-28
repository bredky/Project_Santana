package com.santana.remotebackend.device;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * JPA entity recording a device's last-known network location.
 *
 * <p>Maps to the {@code device_info} table on the remote backend. Each row
 * is the most recent (hostname, IP, port) tuple advertised by a Pi via
 * {@link DeviceInfoController#register}. {@code registeredAt} is refreshed
 * automatically by {@link #touchRegisteredAt()} on every insert and update,
 * so the row's timestamp doubles as a heartbeat.</p>
 */
@Entity
@Table(name = "device_info")
public class DeviceInfo {

    /** Auto-incremented primary key. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique device hostname (e.g. {@code "santana-pi"}). */
    @Column(nullable = false, unique = true, length = 64)
    private String hostname;

    /** Last advertised IP address; sized to fit IPv6. */
    @Column(nullable = false, length = 45)
    private String ip;

    /** Port the local backend is listening on. Defaults to 8081. */
    @Column(nullable = false)
    private Integer port = 8081;

    /** Auto-managed timestamp updated on each insert/update via {@link #touchRegisteredAt()}. */
    @Column(name = "registered_at")
    private LocalDateTime registeredAt;

    /** Required no-arg constructor for JPA. */
    public DeviceInfo() {}

    /**
     * Construct a new device record.
     *
     * @param hostname unique device hostname
     * @param ip       current IP address
     * @param port     port the local backend is listening on
     */
    public DeviceInfo(String hostname, String ip, Integer port) {
        this.hostname = hostname;
        this.ip = ip;
        this.port = port;
    }

    /** Refresh {@link #registeredAt} on every insert and update. */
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

