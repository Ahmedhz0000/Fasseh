package com.transcription.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket configuration using STOMP over SockJS.
 *
 * <p><b>Why STOMP instead of raw WebSocket?</b>
 * STOMP (Simple Text Oriented Messaging Protocol) adds a topic/subscription
 * layer on top of WebSocket. This lets Angular clients subscribe to specific
 * meeting channels ({@code /topic/transcript/{meetingId}}) without extra routing
 * logic on the server side. Spring natively supports STOMP via
 * {@code SimpMessagingTemplate}, which makes broadcasting trivially simple.
 *
 * <p><b>Why SockJS?</b>
 * Some corporate networks, proxies, or firewalls block raw WebSocket connections.
 * SockJS provides transparent fallback (long-polling, streaming) so the
 * application works in restrictive environments — important for a meeting tool.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;

    /**
     * Registers the STOMP endpoint that clients connect to.
     *
     * <p>Clients (Angular) connect to: {@code ws://localhost:8080/ws}
     * SockJS fallback URL:             {@code http://localhost:8080/ws}
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")   // refined to specific origins in production
                .withSockJS();                    // enable SockJS fallback transport
    }

    /**
     * Configures the in-memory message broker.
     *
     * <ul>
     *   <li>{@code /topic} — server → client broadcast (one-to-many)</li>
     *   <li>{@code /queue} — server → client unicast (one-to-one, for future use)</li>
     *   <li>{@code /app}   — client → server messages (routed to @MessageMapping)</li>
     * </ul>
     *
     * <p>In a scaled deployment (Phase 5+), replace
     * {@code enableSimpleBroker} with a full RabbitMQ/ActiveMQ broker relay.
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // Simple in-memory broker for POC
        registry.enableSimpleBroker("/topic", "/queue");

        // Prefix for messages FROM clients TO server-side @MessageMapping handlers
        registry.setApplicationDestinationPrefixes("/app");
    }
}
