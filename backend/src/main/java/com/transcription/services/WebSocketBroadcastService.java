package com.transcription.services;

import com.transcription.dto.request.TranscriptChunkRequest;
import com.transcription.websocket.WebSocketMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

/**
 * Service responsible for broadcasting transcription chunks to WebSocket subscribers.
 *
 * <p><b>Why a dedicated service instead of calling SimpMessagingTemplate directly in the controller?</b>
 * <ol>
 *   <li>Single Responsibility: the controller only handles HTTP, the service handles broadcasting.</li>
 *   <li>Testability: we can unit-test this service by mocking SimpMessagingTemplate.</li>
 *   <li>Reusability: in Phase 2, the persistence service can also call this to re-broadcast from DB.</li>
 * </ol>
 *
 * <p><b>Why constructor injection?</b>
 * Constructor injection ensures the dependency is always present and non-null at instantiation time.
 * It also makes the class easier to test (no Spring context needed — just pass a mock).
 * Spring automatically uses constructor injection when there is exactly one constructor.
 */
@Slf4j              // Lombok: generates a static `log` field using SLF4J
@Service            // Marks this as a Spring-managed service bean
public class WebSocketBroadcastService {

    /**
     * Spring's high-level WebSocket messaging abstraction.
     * Converts a Java object to JSON and sends it to all subscribers of a destination.
     */
    private final SimpMessagingTemplate messagingTemplate;

    // Constructor injection — preferred over @Autowired field injection
    public WebSocketBroadcastService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Broadcasts a transcription chunk to all Angular clients subscribed to the meeting's topic.
     *
     * <p>The STOMP destination follows the pattern: {@code /topic/transcript/{meetingId}}
     * This means each meeting has its own "channel" — Angular subscribes to the correct
     * meeting ID and only receives that meeting's transcriptions.
     *
     * @param request the incoming transcription chunk from the Python service
     */
    public void broadcast(TranscriptChunkRequest request) {
        String destination = "/topic/transcript/" + request.getMeetingId();

        // Map the inbound request DTO to the outbound WebSocket message
        WebSocketMessage message = WebSocketMessage.builder()
                .meetingId(request.getMeetingId())
                .text(request.getText())
                .speaker(request.getSpeaker())
                .timestamp(request.getTimestamp())
                .language(request.getLanguage())
                .confidence(request.getConfidence())
                .type("TRANSCRIPT")
                .build();

        log.debug("Broadcasting to {}: [{}] {}", destination, request.getLanguage(), request.getText());

        messagingTemplate.convertAndSend(destination, message);
    }
}
