package com.example.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
//main application class, entry point for spring boot app
@SpringBootApplication(scanBasePackages = {
        "com.example.demo",
        "com.santana.remotebackend"
})
@EnableJpaRepositories(basePackages = "com.santana.remotebackend")
@EntityScan(basePackages = "com.santana.remotebackend")
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
