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
            select participant.id from Participant participant
            join User account on account.id = participant.userId
            join ProjectMember membership on membership.id.projectId = participant.projectId
                and membership.id.userId = participant.userId
            where participant.meetingId = :meetingId and account.webexUserId = :webexUserId
                and membership.removedAt is null
            """)
    List<Long> findSpeakerParticipantIds(UUID meetingId, String webexUserId);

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

    /** 수집 대상(활성 프로젝트 멤버인 참가자) 중 아직 동의하지 않은 사람 수. 0 이면 전원 동의다. */
    @Query("""
            select count(participant) from Participant participant
            join ProjectMember membership on membership.id.projectId = participant.projectId
                and membership.id.userId = participant.userId
            where participant.meetingId = :meetingId and membership.removedAt is null
                and (participant.consentStatus is null or participant.consentStatus <> com.moa.backend.domain.meeting.enums.ConsentStatus.ACCEPTED)
            """)
    long countUnconsented(UUID meetingId);
}
