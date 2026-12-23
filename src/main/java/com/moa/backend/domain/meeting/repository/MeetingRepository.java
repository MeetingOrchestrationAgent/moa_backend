package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MeetingRepository extends JpaRepository<Meeting, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Meeting> findLockedByMeetingId(UUID meetingId);

    Optional<Meeting> findByWebexMeetingId(String webexMeetingId);

    @Modifying
    @Query(value = """
            INSERT INTO meeting (meeting_id, project_id, webex_meeting_id, webex_scheduled_meeting_id, webex_join_url, title,
                meeting_status, agent_status)
            VALUES (:meetingId, :projectId, :webexMeetingId, :webexScheduledMeetingId, :webexJoinUrl, :title,
                'IN_PROGRESS', 'DISCONNECTED')
            ON CONFLICT (webex_meeting_id) DO NOTHING
            """, nativeQuery = true)
    int registerIfAbsent(UUID meetingId, Long projectId, String webexMeetingId, String webexScheduledMeetingId,
                         String webexJoinUrl, String title);

    @Query("""
            select meeting from Meeting meeting join Participant participant on participant.meetingId = meeting.meetingId
            where meeting.projectId = :projectId and participant.projectId = :projectId and participant.userId = :userId
                and (:status is null or meeting.meetingStatus = :status)
                and (:cursor is null or meeting.meetingId < :cursor)
            order by meeting.meetingId desc
            """)
    List<Meeting> findParticipatedMeetings(Long projectId, Long userId, MeetingStatus status, UUID cursor, Pageable pageable);
}
