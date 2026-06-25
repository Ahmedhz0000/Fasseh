/* This interface defines how to perform database operations (Create, Read, Update, Delete) for TranscriptLine entities. */

package com.transcription.repositories;

import com.transcription.models.TranscriptLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

/**
 * TranscriptLineRepository interface.
 */
@Repository
public interface TranscriptLineRepository extends JpaRepository<TranscriptLine, Long> {
    List<TranscriptLine> findByMeetingIdOrderByTimestampAsc(Long meetingId);
    void deleteByMeetingId(Long meetingId);
}
