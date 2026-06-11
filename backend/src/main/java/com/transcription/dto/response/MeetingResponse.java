package com.transcription.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

/**
 * MeetingResponse DTO.
 * 
 * Exposes meeting metrics to API callers, shielding internal database structures.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MeetingResponse {
    private Long id;
    private String title;
    private String status;
    private String language;
    private Instant startedAt;
    private Instant endedAt;
    private Instant createdAt;
}
