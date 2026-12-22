package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.dto.MeetingParticipantResponse;
import com.moa.backend.domain.meeting.entity.Participant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ParticipantRepository extends JpaRepository<Participant, Long> {

    Optional<Participant> findByMeetingIdAndUserId(UUID meetingId, Long userId);

    Optional<Participant> findByIdAndMeetingIdAndProjectId(Long id, UUID meetingId, Long projectId);

    @Query("""
            select new com.moa.backend.domain.meeting.dto.MeetingParticipantResponse(participant, account.name)
            from Participant participant join User account on account.id = participant.userId
            where participant.meetingId = :meetingId and participant.projectId = :projectId
                and (:cursor is null or participant.id < :cursor)
            order by participant.id desc
            """)
    List<MeetingParticipantResponse> findMeetingParticipants(UUID meetingId, Long projectId, Long cursor, Pageable pageable);

    @Query("""
            select participant.userId from Participant participant
            join ProjectMember membership on membership.id.projectId = participant.projectId
                and membership.id.userId = participant.userId
            where participant.meetingId = :meetingId and membership.removedAt is null
            """)
    Set<Long> findActiveUserIds(UUID meetingId);
}
