/*  This class configures global CORS rules in a Spring Boot backend so that a frontend (Angular on localhost:4200) 
 can safely communicate with it. */

package com.transcription.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.List;

/**
 * Global CORS (Cross-Origin Resource Sharing) configuration.
 *
 * <p>In Phase 1, the Angular dev server runs on {@code http://localhost:4200}
 * and sends HTTP requests to the Spring Boot server on {@code http://localhost:8080}.
 * Browsers block cross-origin requests by default unless the server explicitly
 * allows them via CORS headers. This bean adds those headers globally to every
 * response, so we don't need {@code @CrossOrigin} on every controller.
 *
 * <p>In production, replace {@code localhost:4200} with your real domain.
 */
@Configuration
public class CorsConfig {

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();

        // Angular dev server
        config.setAllowedOriginPatterns(List.of(
                "http://localhost:4200",
                "http://127.0.0.1:4200"
        ));

        // Allow all standard HTTP methods
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));

        // Allow all headers (Authorization header needed for JWT in Phase 3)
        config.setAllowedHeaders(List.of("*"));

        // Allow cookies / Authorization header to be sent
        config.setAllowCredentials(true);

        // Cache preflight response for 1 hour (reduces OPTIONS requests)
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        return new CorsFilter(source);
    }
}
