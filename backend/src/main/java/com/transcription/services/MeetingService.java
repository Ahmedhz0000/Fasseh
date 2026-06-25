package com.transcription.services;

import com.transcription.models.Meeting;
import com.transcription.models.User;
import com.transcription.repositories.MeetingRepository;
import com.transcription.repositories.SummaryRepository;
import com.transcription.repositories.TranscriptLineRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * MeetingService.
 * 
 * Manages lifecycle operations for meeting sessions.
 */
@Slf4j
@Service
public class MeetingService {

    private final MeetingRepository meetingRepository;
    private final SummaryService summaryService;
    private final SummaryRepository summaryRepository;
    private final TranscriptLineRepository transcriptLineRepository;

    public MeetingService(MeetingRepository meetingRepository, 
                          SummaryService summaryService,
                          SummaryRepository summaryRepository,
                          TranscriptLineRepository transcriptLineRepository) {
        this.meetingRepository = meetingRepository;
        this.summaryService = summaryService;
        this.summaryRepository = summaryRepository;
        this.transcriptLineRepository = transcriptLineRepository;
    }

    @Transactional
    public Meeting createMeeting(String title, User user) {
        Meeting meeting = Meeting.builder()
                .title(title)
                .status("ACTIVE")
                .user(user)
                .build();
        return meetingRepository.save(meeting);
    }

    @Transactional(readOnly = true)
    public List<Meeting> getMeetingsForUser(User user) {
        return meetingRepository.findByUserOrderByCreatedAtDesc(user);
    }

    @Transactional(readOnly = true)
    public List<Meeting> getAllMeetings() {
        return meetingRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Optional<Meeting> getMeetingById(Long id) {
        return meetingRepository.findById(id);
    }

    @Transactional
    public Optional<Meeting> endMeeting(Long id) {
        return meetingRepository.findById(id).map(meeting -> {
            meeting.setStatus("COMPLETED");
            meeting.setEndedAt(Instant.now());
            log.info("Meeting {} marked as completed.", id);
            Meeting savedMeeting = meetingRepository.save(meeting);

            // Trigger summary generation asynchronously to unblock the API response immediately
            CompletableFuture.runAsync(() -> {
                try {
                    summaryService.generateSummaryForMeeting(id);
                } catch (Exception e) {
                    log.error("Failed to generate summary for meeting " + id, e);
                }
            });

            return savedMeeting;
        });
    }

    @Transactional
    public boolean deleteMeeting(Long id) {
        if (meetingRepository.existsById(id)) {
            summaryRepository.deleteByMeetingId(id);
            transcriptLineRepository.deleteByMeetingId(id);
            meetingRepository.deleteById(id);
            log.info("Meeting {} and its associated data deleted.", id);
            return true;
        }
        return false;
    }
}
