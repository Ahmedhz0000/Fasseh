package com.transcription.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

/**
 * TranscriptLineResponse DTO.
 * 
 * Exposes individual transcribed segment lines back to API consumers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranscriptLineResponse {
    private Long id;
    private Long meetingId;
    private Instant timestamp;
    private String speaker;
    private String text;
    private Double confidence;
    private String language;
}
