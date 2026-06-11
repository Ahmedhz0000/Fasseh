package com.transcription.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO representing a single transcription chunk sent from the Python service.
 *
 * <p><b>Why a DTO and not the entity directly?</b>
 * DTOs decouple the API contract from the internal domain model. If we change the
 * database schema (Phase 2), the Python service doesn't need to change. The
 * controller maps this DTO into whatever the service layer needs.
 *
 * <p>Fields are validated with Bean Validation annotations so we never process
 * malformed data — invalid requests are rejected with a 400 before reaching business logic.
 */
@Data                   // Lombok: generates getters, setters, equals, hashCode, toString
@Builder                // Lombok: enables TranscriptChunkRequest.builder()...build()
@NoArgsConstructor      // Lombok: required for Jackson deserialization
@AllArgsConstructor     // Lombok: required for @Builder
public class TranscriptChunkRequest {

    /**
     * The meeting this transcription chunk belongs to.
     * In Phase 1 this is the hardcoded string {@code "demo-meeting-1"}.
     * In Phase 2+ this will be a UUID validated against the database.
     */
    @NotBlank(message = "meetingId must not be blank")
    private String meetingId;

    /**
     * The transcribed text for this audio chunk.
     * Faster-Whisper produces this from a 2–3 second audio window.
     */
    @NotBlank(message = "text must not be blank")
    private String text;

    /**
     * Speaker label from diarization (Phase 5).
     * In Phase 1 this is null or "Speaker 1" as a placeholder.
     */
    private String speaker;

    /**
     * ISO-8601 timestamp of when this chunk was captured.
     * Example: "2024-01-15T10:30:45.123Z"
     * Sent by the Python service so timestamps reflect actual speech time,
     * not server-receive time.
     */
    @NotBlank(message = "timestamp must not be blank")
    private String timestamp;

    /**
     * BCP-47 language code detected by Faster-Whisper.
     * Example: "en", "fr", "ar" — auto-detected per chunk.
     */
    private String language;

    /**
     * Whisper's confidence score for this transcription (0.0 – 1.0).
     * Useful for filtering low-confidence segments in Phase 2+.
     */
    private Double confidence;
}
