package com.transcription.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request body for creating a new meeting.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CreateMeetingRequest {
    @NotBlank(message = "Meeting title is required")
    private String title;
}
