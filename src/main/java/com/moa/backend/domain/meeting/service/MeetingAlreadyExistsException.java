package com.moa.backend.domain.meeting.service;

import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.Getter;

import java.util.UUID;

@Getter
public final class MeetingAlreadyExistsException extends CustomException {

    private final UUID meetingId;

    public MeetingAlreadyExistsException(UUID meetingId) {
        super(ErrorCode.MEETING_EXISTS);
        this.meetingId = meetingId;
    }
}
