package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.entity.Participant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {

    Optional<Participant> findByMeetingIdAndUserId(UUID meetingId, Long userId);
}
