package com.moa.backend.domain.meeting.repository;

import com.moa.backend.domain.meeting.entity.MeetingInvite;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MeetingInviteRepository extends JpaRepository<MeetingInvite, String> {
}
