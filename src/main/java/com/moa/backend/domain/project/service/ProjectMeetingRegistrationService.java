package com.moa.backend.domain.project.service;

import com.moa.backend.domain.meeting.dto.MeetingRegistrationRequest;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.meeting.service.MeetingAlreadyExistsException;
import com.moa.backend.domain.meeting.service.WebexJoinUrlResolver;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProjectMeetingRegistrationService {

    private static final int MAX_WEBEX_MEETING_ID_LENGTH = 255;
    private static final int MAX_TITLE_LENGTH = 100;
    private static final String WEBEX_DOMAIN = "webex.com";

    private final ProjectService projectService;
    private final MeetingRepository meetingRepository;
    private final ParticipantRepository participantRepository;
    private final WebexJoinUrlResolver joinUrls;

    @Transactional
    public MeetingResponse registerMeeting(Long projectId, Long userId, MeetingRegistrationRequest request) {
        projectService.lockProject(projectId);
        projectService.requireMember(projectId, userId);
        String webexMeetingId = requireText(request.getWebexMeetingId(), MAX_WEBEX_MEETING_ID_LENGTH);
        String title = requireText(request.getTitle(), MAX_TITLE_LENGTH);
        String webexJoinUrl = validateJoinUrl(request.getWebexJoinUrl());
        String webexScheduledMeetingId = optionalText(request.getWebexScheduledMeetingId(), MAX_WEBEX_MEETING_ID_LENGTH);

        UUID meetingId = UUID.randomUUID();
        int inserted = meetingRepository.registerIfAbsent(meetingId, projectId, webexMeetingId, webexScheduledMeetingId,
                webexJoinUrl, title);

        if (inserted == 0) {
            rejectDuplicate(projectId, webexMeetingId);
        }

        Meeting meeting = meetingRepository.findById(meetingId).orElseThrow();
        participantRepository.save(new Participant(meeting, userId, ParticipantRole.HOST));
        // 초대 링크를 AI 입장 전에도 만들 수 있게 참가 주소를 미리 받아 둔다. 실패하면 나중에 다시 조회한다
        joinUrls.tryResolve(meeting, userId);
        return new MeetingResponse(meeting);
    }

    private void rejectDuplicate(Long projectId, String webexMeetingId) {
        Meeting existingMeeting = meetingRepository.findByWebexMeetingId(webexMeetingId)
                .filter(meeting -> meeting.getProjectId().equals(projectId))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_EXISTS));
        throw new MeetingAlreadyExistsException(existingMeeting.getMeetingId());
    }

    private String requireText(String value, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        return value.strip();
    }

    private String optionalText(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return requireText(value, maxLength);
    }

    private String validateJoinUrl(String value) {
        if (value == null) {
            return null;
        }

        try {
            URI url = URI.create(value.strip());
            if (url.getHost() == null || url.getUserInfo() != null) {
                throw new CustomException(ErrorCode.INVALID_REQUEST);
            }

            String host = url.getHost().toLowerCase(Locale.ROOT);
            if (!host.equals(WEBEX_DOMAIN) && !host.endsWith("." + WEBEX_DOMAIN)) {
                throw new CustomException(ErrorCode.INVALID_REQUEST);
            }

            return url.toString();
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }
}
