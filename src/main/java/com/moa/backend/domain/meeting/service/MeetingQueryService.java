package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.MeetingDetailResponse;
import com.moa.backend.domain.meeting.dto.MeetingListResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantListResponse;
import com.moa.backend.domain.meeting.dto.MeetingParticipantResponse;
import com.moa.backend.domain.meeting.dto.MeetingResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.domain.project.entity.ProjectMemberId;
import com.moa.backend.domain.project.repository.ProjectMemberRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MeetingQueryService {

    private static final int MAX_PAGE_SIZE = 100;
    private final MeetingRepository meetingRepository;
    private final ParticipantRepository participantRepository;
    private final ParticipantService participantService;
    private final ProjectMemberRepository projectMemberRepository;

    public MeetingDetailResponse getMeeting(UUID meetingId, Long userId) {
        Participant participant = participantService.requireParticipant(meetingId, userId);
        Meeting meeting = findParticipantMeeting(participant);

        boolean consentSatisfied = participantRepository.countUnconsented(meetingId) == 0;
        return new MeetingDetailResponse(meeting, participant, consentSatisfied);
    }

    /**
     * Webex 회의 ID 로 등록된 MOA 회의를 찾는다 (A03).
     * 등록되지 않은 회의와, 회의가 속한 프로젝트의 활성 멤버가 아닌 사용자는 똑같이 404 를 받는다.
     * 다른 프로젝트 회의의 존재를 드러내지 않기 위해서다.
     */
    public MeetingResponse findByWebex(String webexMeetingId, Long userId) {
        if (webexMeetingId == null || webexMeetingId.isBlank()) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        return meetingRepository.findByWebexMeetingId(webexMeetingId.strip())
                .filter(meeting -> projectMemberRepository
                        .findByIdAndRemovedAtIsNull(new ProjectMemberId(meeting.getProjectId(), userId)).isPresent())
                .map(MeetingResponse::new)
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
    }

    public MeetingListResponse listMeetings(Long projectId, Long userId, String cursor, int size, String meetingStatus) {
        ProjectMemberId membershipId = new ProjectMemberId(projectId, userId);
        if (projectMemberRepository.findByIdAndRemovedAtIsNull(membershipId).isEmpty()) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        PageRequest page = pageWithLookahead(size);
        UUID beforeMeetingId = parseMeetingCursor(cursor);
        MeetingStatus status = parseMeetingStatus(meetingStatus);
        List<Meeting> meetings = meetingRepository.findParticipatedMeetings(projectId, userId, status, beforeMeetingId, page);
        List<MeetingResponse> items = meetings.stream().limit(size).map(MeetingResponse::new).toList();
        String nextCursor = meetings.size() > size ? encodeCursor(items.getLast().getMeetingId().toString()) : null;
        return new MeetingListResponse(items, nextCursor);
    }

    public MeetingParticipantListResponse listParticipants(UUID meetingId, Long userId, String cursor, int size) {
        Participant participant = participantService.requireParticipant(meetingId, userId);
        Meeting meeting = findParticipantMeeting(participant);
        PageRequest page = pageWithLookahead(size);
        Long beforeParticipantId = parseParticipantCursor(cursor);
        List<MeetingParticipantResponse> participants = participantRepository.findMeetingParticipants(
                meetingId, meeting.getProjectId(), beforeParticipantId, page);
        if (participants.size() <= size) {
            return new MeetingParticipantListResponse(participants, null);
        }

        List<MeetingParticipantResponse> items = participants.subList(0, size);
        return new MeetingParticipantListResponse(items, encodeCursor(items.getLast().getParticipantId()));
    }

    private Meeting findParticipantMeeting(Participant participant) {
        return meetingRepository.findById(participant.getMeetingId())
                .filter(meeting -> meeting.getProjectId().equals(participant.getProjectId()))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
    }

    private PageRequest pageWithLookahead(int size) {
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        return PageRequest.of(0, size + 1);
    }

    private MeetingStatus parseMeetingStatus(String status) {
        if (status == null) {
            return null;
        }

        try {
            return MeetingStatus.valueOf(status);
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private UUID parseMeetingCursor(String cursor) {
        if (cursor == null) {
            return null;
        }

        try {
            return UUID.fromString(decodeCursor(cursor));
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private Long parseParticipantCursor(String cursor) {
        if (cursor == null) {
            return null;
        }

        try {
            long participantId = Long.parseLong(decodeCursor(cursor));
            if (participantId < 1) {
                throw new CustomException(ErrorCode.INVALID_REQUEST);
            }
            return participantId;
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private String decodeCursor(String cursor) {
        byte[] bytes = Base64.getUrlDecoder().decode(cursor);
        return new String(bytes, StandardCharsets.US_ASCII);
    }

    private String encodeCursor(String id) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.US_ASCII));
    }
}
