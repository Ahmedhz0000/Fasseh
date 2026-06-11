package com.transcription.services;

import com.transcription.dto.request.TranscriptChunkRequest;
import com.transcription.models.Meeting;
import com.transcription.models.TranscriptLine;
import com.transcription.repositories.MeetingRepository;
import com.transcription.repositories.TranscriptLineRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.List;

/**
 * TranscriptService.
 * 
 * Handles business logic for persisting and retrieving transcriptions.
 */
@Slf4j
@Service
public class TranscriptService {

    private final TranscriptLineRepository transcriptLineRepository;
    private final MeetingRepository meetingRepository;
    private final WebSocketBroadcastService broadcastService;

    public TranscriptService(TranscriptLineRepository transcriptLineRepository,
                             MeetingRepository meetingRepository,
                             WebSocketBroadcastService broadcastService) {
      this.transcriptLineRepository = transcriptLineRepository;
      this.meetingRepository = meetingRepository;
      this.broadcastService = broadcastService;
    }

    /**
     * Persist a transcription segment into database and broadcast it to WebSocket topics.
     */
    @Transactional
    public void saveAndBroadcast(TranscriptChunkRequest request) {
        // Resolve or create meeting fallback (important for demo pipeline)
        Meeting meeting = resolveMeeting(request.getMeetingId());

        // Parse timestamp safely
        Instant timestamp;
        try {
            timestamp = Instant.parse(request.getTimestamp());
        } catch (Exception e) {
            timestamp = Instant.now();
        }

        // Map DTO to Entity
        TranscriptLine line = TranscriptLine.builder()
                .meeting(meeting)
                .text(request.getText())
                .speaker(request.getSpeaker() != null ? request.getSpeaker() : "Speaker 1")
                .timestamp(timestamp)
                .confidence(request.getConfidence())
                .language(request.getLanguage())
                .build();

        transcriptLineRepository.save(line);
        log.debug("Saved transcript line to database: {}", line.getId());

        // Forward to websocket
        broadcastService.broadcast(request);
    }

    /**
     * Retrieve full transcripts for a meeting.
     */
    @Transactional(readOnly = true)
    public List<TranscriptLine> getTranscriptForMeeting(Long meetingId) {
        return transcriptLineRepository.findByMeetingIdOrderByTimestampAsc(meetingId);
    }

    /**
     * Resolves a meeting entity by ID. Creates a guest fallback meeting if not found.
     * This ensures the transcription pipeline never fails on empty databases during testing.
     */
    private Meeting resolveMeeting(String meetingIdStr) {
        Long id;
        try {
            id = Long.parseLong(meetingIdStr);
        } catch (NumberFormatException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid meeting ID: must be a numeric value");
        }

        return meetingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found with ID: " + id));
    }
}
