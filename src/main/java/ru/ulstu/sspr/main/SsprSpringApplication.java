package ru.ulstu.sspr.main;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Spring Boot entry point for Lab 2.5 distributed SOA matrix sorting services.
 */
@SpringBootApplication(scanBasePackages = "ru.ulstu.sspr")
@EnableAsync
public class SsprSpringApplication {
    public static void main(String[] args) {
        SpringApplication.run(SsprSpringApplication.class, args);
    }
}
