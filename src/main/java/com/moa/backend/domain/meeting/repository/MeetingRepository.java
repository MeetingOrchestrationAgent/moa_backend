package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.entity.Meeting;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface MeetingRepository extends JpaRepository<Meeting, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Meeting> findLockedByMeetingId(UUID meetingId);
}
