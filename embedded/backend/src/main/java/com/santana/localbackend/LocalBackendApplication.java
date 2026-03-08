package com.santana.localbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class LocalBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(LocalBackendApplication.class, args);
	}

}
