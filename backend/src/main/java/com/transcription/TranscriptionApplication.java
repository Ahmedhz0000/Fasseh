package com.transcription;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application entry point.
 *
 * <p>{@code @SpringBootApplication} is a meta-annotation that combines:
 * <ul>
 *   <li>{@code @Configuration} — marks this as a Spring configuration class</li>
 *   <li>{@code @EnableAutoConfiguration} — activates Spring Boot's auto-config</li>
 *   <li>{@code @ComponentScan} — scans this package and all sub-packages for beans</li>
 * </ul>
 */
@SpringBootApplication
public class TranscriptionApplication {

    public static void main(String[] args) {
        SpringApplication.run(TranscriptionApplication.class, args);
    }
}
