package com.example.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

/**
 * Entry point for the remote (cloud-tier) Spring Boot application.
 *
 * <p>This service acts as the central archive for device logs synced from edge devices
 * (Raspberry Pi). It exposes a REST API consumed by the local backend's {@code LogSyncScheduler}
 * and persists all incoming logs to a cloud-hosted MySQL database.</p>
 *
 * <p>Component scanning is explicitly configured to include both the {@code com.example.demo}
 * bootstrap package and the {@code com.santana.remotebackend} package where the domain
 * classes ({@code DeviceLog}, {@code DeviceLogController}, etc.) live.</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.example.demo",
        "com.santana.remotebackend"
})
@EnableJpaRepositories(basePackages = "com.santana.remotebackend")
@EntityScan(basePackages = "com.santana.remotebackend")
public class DemoApplication {

    /**
     * Application entry point. Bootstraps the Spring context and starts the embedded web server.
     *
     * @param args command-line arguments passed to the JVM at startup
     */
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
