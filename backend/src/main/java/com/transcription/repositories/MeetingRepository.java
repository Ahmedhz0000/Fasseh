/* This interface defines how to perform database operations (Create, Read, Update, Delete) for Meeting entities. */

package com.transcription.repositories;

import com.transcription.models.Meeting;
import com.transcription.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

/**
 * MeetingRepository interface.
 */
@Repository
public interface MeetingRepository extends JpaRepository<Meeting, Long> {
    List<Meeting> findByUserOrderByCreatedAtDesc(User user);
}
