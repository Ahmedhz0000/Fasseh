package com.transcription.controllers;

import com.transcription.dto.request.LoginRequest;
import com.transcription.dto.request.RegisterRequest;
import com.transcription.dto.response.AuthResponse;
import com.transcription.services.AuthService;
import com.transcription.services.MeetingService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

/**
 * Controller exposing authentication endpoints and a public transcription start/stop proxy.
 *
 * <p>The start/stop endpoints are lightweight proxies: they forward the command to the
 * Python FastAPI service and then perform Spring Boot-side bookkeeping (e.g. marking
 * the meeting COMPLETED and triggering AI summary generation on stop).
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final MeetingService meetingService;

    public AuthController(AuthService authService, MeetingService meetingService) {
        this.authService = authService;
        this.meetingService = meetingService;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        AuthResponse response = authService.register(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        AuthResponse response = authService.login(request);
        return ResponseEntity.ok(response);
    }

    // -----------------------------------------------------------------------
    // Transcription proxy endpoints
    // -----------------------------------------------------------------------

    /** Forward a start-transcription request to the Python FastAPI service. */
    @PostMapping("/transcribe/start/{id}")
    public ResponseEntity<?> startTranscription(
            @PathVariable Long id,
            @RequestParam(defaultValue = "en") String language,
            @RequestParam(defaultValue = "2") int chunk_duration) {
        try {
            String pythonServiceUrl = String.format(
                    "http://localhost:8000/api/transcribe/start/%d?language=%s&chunk_duration=%d",
                    id, language, chunk_duration);
            RestTemplate restTemplate = new RestTemplate();
            ResponseEntity<String> response = restTemplate.postForEntity(pythonServiceUrl, null, String.class);
            return ResponseEntity.ok(response.getBody());
        } catch (Exception e) {
            log.error("Failed to communicate with Python service on start for meeting {}: {}", id, e.getMessage());
            return ResponseEntity.status(500)
                    .body("Failed to communicate with Python service: " + e.getMessage());
        }
    }

    /**
     * Stop transcription: forward the stop command to Python, then atomically mark
     * the meeting as COMPLETED and trigger AI summary generation on the Spring Boot side.
     *
     * <p>Doing both operations here (rather than relying on a separate frontend PATCH)
     * ensures the summary is always generated even if the Angular follow-up call fails.
     */
    @PostMapping("/transcribe/stop/{id}")
    public ResponseEntity<?> stopTranscription(@PathVariable Long id) {
        // 1. Forward the stop signal to the Python mic-capture worker.
        try {
            String pythonServiceUrl = String.format("http://localhost:8000/api/transcribe/stop/%d", id);
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
            org.springframework.http.HttpEntity<String> entity =
                    new org.springframework.http.HttpEntity<>("{}", headers);
            RestTemplate restTemplate = new RestTemplate();
            restTemplate.postForEntity(pythonServiceUrl, entity, String.class);
            log.info("Python worker stopped for meeting {}", id);
        } catch (Exception e) {
            // Log but do not abort — we still want to close the meeting in the DB.
            log.warn("Could not forward stop to Python service for meeting {}: {}", id, e.getMessage());
        }

        // 2. Mark the meeting COMPLETED in the DB and trigger AI summary generation.
        //    MeetingService.endMeeting() sets endedAt, changes status → COMPLETED,
        //    then calls SummaryService.generateSummaryForMeeting() with full transcript.
        try {
            meetingService.endMeeting(id);
            log.info("Meeting {} marked COMPLETED and summary generation triggered.", id);
        } catch (Exception e) {
            log.error("Failed to end meeting {} on the backend: {}", id, e.getMessage());
            return ResponseEntity.status(500)
                    .body("Session stopped but failed to finalise meeting record: " + e.getMessage());
        }

        return ResponseEntity.ok("{\"status\":\"stopped\",\"meeting_id\":" + id + "}");
    }
}
