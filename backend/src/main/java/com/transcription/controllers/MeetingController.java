package com.transcription.controllers;

import com.transcription.dto.request.CreateMeetingRequest;
import com.transcription.dto.response.MeetingResponse;
import com.transcription.dto.response.SummaryResponse;
import com.transcription.dto.response.TranscriptLineResponse;
import com.transcription.models.Meeting;
import com.transcription.models.Summary;
import com.transcription.services.MeetingService;
import com.transcription.services.SummaryService;
import com.transcription.services.TranscriptService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * MeetingController.
 * 
 * Exposes API endpoints for retrieving meeting statuses, transcripts, and summaries.
 */
@RestController
@RequestMapping("/api/meetings")
public class MeetingController {

    private final MeetingService meetingService;
    private final TranscriptService transcriptService;
    private final SummaryService summaryService;

    // Constructor injection
    public MeetingController(MeetingService meetingService, 
                             TranscriptService transcriptService,
                             SummaryService summaryService) {
        this.meetingService = meetingService;
        this.transcriptService = transcriptService;
        this.summaryService = summaryService;
    }

    /**
     * POST /api/meetings
     * Create a new meeting session.
     */
    @PostMapping
    public ResponseEntity<MeetingResponse> createMeeting(@Valid @RequestBody CreateMeetingRequest request) {
        // Since user auth is Phase 3 guest-only, pass null for user
        Meeting meeting = meetingService.createMeeting(request.getTitle(), null);
        return ResponseEntity.ok(mapToMeetingResponse(meeting));
    }

    /**
     * GET /api/meetings
     * List all meetings. In Phase 3, this will be filtered to the authenticated user.
     */
    @GetMapping
    public ResponseEntity<List<MeetingResponse>> getAllMeetings() {
        List<MeetingResponse> responses = meetingService.getAllMeetings().stream()
                .map(this::mapToMeetingResponse)
                .collect(Collectors.toList());
        return ResponseEntity.ok(responses);
    }

    /**
     * GET /api/meetings/{id}
     * Retrieve metadata for a single meeting session.
     */
    @GetMapping("/{id}")
    public ResponseEntity<MeetingResponse> getMeetingById(@PathVariable Long id) {
        return meetingService.getMeetingById(id)
                .map(this::mapToMeetingResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/meetings/{id}/transcript
     * Retrieve the chronological transcript lines captured for a meeting session.
     */
    @GetMapping("/{id}/transcript")
    public ResponseEntity<List<TranscriptLineResponse>> getTranscript(@PathVariable Long id) {
        // First check if the meeting exists
        if (meetingService.getMeetingById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        List<TranscriptLineResponse> responses = transcriptService.getTranscriptForMeeting(id).stream()
                .map(line -> TranscriptLineResponse.builder()
                        .id(line.getId())
                        .meetingId(line.getMeeting().getId())
                        .timestamp(line.getTimestamp())
                        .speaker(line.getSpeaker())
                        .text(line.getText())
                        .confidence(line.getConfidence())
                        .language(line.getLanguage())
                        .build())
                .collect(Collectors.toList());

        return ResponseEntity.ok(responses);
    }

    /**
     * PATCH /api/meetings/{id}/end
     * Signal that a meeting is completed, allowing AI operations to run in Phase 4.
     */
    @PatchMapping("/{id}/end")
    public ResponseEntity<MeetingResponse> endMeeting(@PathVariable Long id) {
        return meetingService.endMeeting(id)
                .map(this::mapToMeetingResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /api/meetings/{id}/summary
     * Retrieve the AI summary generated for a completed meeting session.
     */
    @GetMapping("/{id}/summary")
    public ResponseEntity<SummaryResponse> getMeetingSummary(@PathVariable Long id) {
        return summaryService.getSummaryByMeetingId(id)
                .map(this::mapToSummaryResponse)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Helper to map Meeting Entity to MeetingResponse DTO.
     */
    private MeetingResponse mapToMeetingResponse(Meeting meeting) {
        return MeetingResponse.builder()
                .id(meeting.getId())
                .title(meeting.getTitle())
                .status(meeting.getStatus())
                .language(meeting.getLanguage())
                .startedAt(meeting.getStartedAt())
                .endedAt(meeting.getEndedAt())
                .createdAt(meeting.getCreatedAt())
                .build();
    }

    /**
     * Helper to map Summary Entity to SummaryResponse DTO.
     */
    private SummaryResponse mapToSummaryResponse(Summary summary) {
        return SummaryResponse.builder()
                .id(summary.getId())
                .meetingId(summary.getMeeting().getId())
                .summaryText(summary.getSummaryText())
                .keyDecisions(summary.getKeyDecisions())
                .actionItems(summary.getActionItems())
                .risks(summary.getRisks())
                .nextSteps(summary.getNextSteps())
                .generatedAt(summary.getGeneratedAt())
                .build();
    }

    /**
     * DELETE /api/meetings/{id}
     * Delete a meeting session and its associated data.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteMeeting(@PathVariable Long id) {
        if (meetingService.deleteMeeting(id)) {
            return ResponseEntity.noContent().build();
        } else {
            return ResponseEntity.notFound().build();
        }
    }
}
