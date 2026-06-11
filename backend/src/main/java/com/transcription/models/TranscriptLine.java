package com.transcription.models;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.Instant;

/**
 * TranscriptLine Entity.
 * 
 * Represents a saved block of transcribed speech. Maps to the {@code transcript_lines}
 * table, linking individual lines to their parent meeting.
 */
@Entity
@Table(name = "transcript_lines")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranscriptLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "meeting_id")
    private Meeting meeting;

    @Builder.Default
    @Column(nullable = false)
    private Instant timestamp = Instant.now();

    private String speaker;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    private Double confidence;

    private String language;
}
