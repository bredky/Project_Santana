package com.santana.localbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestTemplate;

/**
 * Entry point for the local (Pi-side) Spring Boot backend.
 *
 * <p>This service runs on the Raspberry Pi and is the dashboard's first
 * stop: it serves the static frontend, validates JWTs issued by the
 * remote backend, drives the Python tuning core via REST, and persists
 * presets and audit logs to the on-device MySQL instance.</p>
 *
 * <p>{@code @EnableScheduling} activates {@link com.santana.localbackend.service.LogSyncScheduler},
 * which periodically pushes unsynced {@code skeleton_log} rows to the
 * remote backend.</p>
 */
@SpringBootApplication
@EnableScheduling
public class LocalBackendApplication {

	/**
	 * Bootstraps the Spring context and starts the embedded web server.
	 *
	 * @param args command-line arguments forwarded to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(LocalBackendApplication.class, args);
	}

	/**
	 * Provides the application-wide {@link RestTemplate} bean used for
	 * outbound HTTP calls (Python core, remote log sync, etc.).
	 *
	 * @return a default {@link RestTemplate} instance
	 */
	@Bean
	public RestTemplate restTemplate() {
		return new RestTemplate();
	}
}
