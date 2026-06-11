/* This class defines the structure of a WebSocket message that is sent from the backend server to the frontend Angular application. */

package com.transcription.websocket;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Outbound WebSocket message pushed to Angular subscribers.
 *
 * <p>This is the payload that Angular's {@code WebSocketService} receives on
 * {@code /topic/transcript/{meetingId}}. It is serialized to JSON by
 * Spring's Jackson integration automatically.
 *
 * <p><b>Design note:</b> We keep this separate from {@link com.transcription.dto.request.TranscriptChunkRequest}
 * because the inbound and outbound contracts can evolve independently.
 * For example, we might add server-generated fields (e.g., a DB-assigned ID)
 * to the outbound message in Phase 2 without changing the Python service's payload.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WebSocketMessage {

    /** Meeting this line belongs to. Angular uses this to route to the right view. */
    private String meetingId;

    /** The transcribed text to display as a subtitle. */
    private String text;

    /** Speaker label — null in Phase 1, populated in Phase 5 (diarization). */
    private String speaker;

    /** ISO-8601 timestamp of when this speech occurred. */
    private String timestamp;

    /** Detected language code, e.g. "en", "fr". */
    private String language;

    /** Whisper confidence score (0.0 – 1.0). Can be shown as visual indicator in UI. */
    private Double confidence;

    /** Message type for future use — allows Angular to distinguish transcript vs control messages. */
    @Builder.Default
    private String type = "TRANSCRIPT";
}
