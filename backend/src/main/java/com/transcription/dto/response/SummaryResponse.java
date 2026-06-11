package com.transcription.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

/**
 * Response DTO exposing meeting summarization intelligence.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SummaryResponse {
    private Long id;
    private Long meetingId;
    private String summaryText;
    private String keyDecisions;
    private String actionItems;
    private String risks;
    private String nextSteps;
    private Instant generatedAt;
}
