package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.entity.Participant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {

    Optional<Participant> findByMeetingIdAndUserId(UUID meetingId, Long userId);

    @Query("""
            select participant.userId from Participant participant
            join ProjectMember membership on membership.id.projectId = participant.projectId
                and membership.id.userId = participant.userId
            where participant.meetingId = :meetingId and membership.removedAt is null
            """)
    Set<Long> findActiveUserIds(UUID meetingId);
}
