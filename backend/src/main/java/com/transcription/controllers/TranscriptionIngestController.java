package com.transcription.controllers;

import com.transcription.dto.request.TranscriptChunkRequest;
import com.transcription.services.TranscriptService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller that receives transcription chunks from the Python speech service.
 *
 * <p><b>Architectural note — why HTTP POST instead of a direct WebSocket from Python?</b>
 * <ul>
 *   <li>HTTP is simpler to implement in Python (one {@code requests.post()} call).</li>
 *   <li>HTTP gives us a request/response cycle — Python knows if the server accepted the chunk.</li>
 *   <li>The ingest endpoint can later be protected with an API key (Phase 3).</li>
 *   <li>Spring Boot acts as the single WebSocket hub — cleaner architecture.</li>
 * </ul>
 *
 * <p><b>Flow:</b>
 * {@code Python → POST /api/ingest/transcript → this controller → TranscriptService → Angular}
 *
 * <p><b>Why {@code @RestController}?</b>
 * {@code @RestController} = {@code @Controller} + {@code @ResponseBody}.
 * Every method's return value is automatically serialized to JSON.
 */
@Slf4j
@RestController
@RequestMapping("/api/ingest")
public class TranscriptionIngestController {

    private final TranscriptService transcriptService;

    // Constructor injection — explicit, testable, no hidden dependencies
    public TranscriptionIngestController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    /**
     * Receives a single transcription chunk from the Python service.
     *
     * <p>{@code @Valid} triggers Bean Validation on the request body.
     * If any {@code @NotBlank} constraint fails, Spring returns HTTP 400
     * with validation error details automatically — no manual null-checks needed.
     *
     * @param request the transcription chunk (meetingId, text, speaker, timestamp, language, confidence)
     * @return HTTP 200 OK with a simple acknowledgment payload
     */
    @PostMapping("/transcript")
    public ResponseEntity<String> ingestTranscript(@Valid @RequestBody TranscriptChunkRequest request) {
        log.info("Received chunk for meeting [{}]: '{}'", request.getMeetingId(), request.getText());

        transcriptService.saveAndBroadcast(request);

        // Simple acknowledgment — Python uses this to confirm delivery
        return ResponseEntity.ok("ACK");
    }

    /**
     * Health check endpoint — Python can ping this before starting transcription.
     *
     * @return HTTP 200 with status message
     */
    @GetMapping("/health")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Transcription ingest service is running");
    }
}
