/* This interface defines how to perform database operations (Create, Read, Update, Delete) for Summary entities. */

package com.transcription.repositories;

import com.transcription.models.Summary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

/**
 * SummaryRepository interface.
 */
@Repository
public interface SummaryRepository extends JpaRepository<Summary, Long> {
    Optional<Summary> findByMeetingId(Long meetingId);
    void deleteByMeetingId(Long meetingId);
}
