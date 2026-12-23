package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.AgentJoinResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.oauth.WebexMeetingClient;
import com.moa.backend.global.security.oauth.WebexTokenStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A04 AI 입장. 회의 관리자가 요청하면 봇에 M01 JOIN 을 보낸다.
 * 회의 행을 잠근 채 명령을 보내므로, 봇의 첫 M02 보고는 새 연결 ID 가 저장된 뒤에 처리된다.
 */
@Service
@RequiredArgsConstructor
public class MeetingAgentService {

    static final Set<AgentStatus> ACTIVE = Set.of(AgentStatus.CONNECTING, AgentStatus.LOBBY, AgentStatus.CONNECTED, AgentStatus.RECONNECTING);

    private final MeetingRepository meetingRepository;
    private final ParticipantService participantService;
    private final WebexTokenStore webexTokens;
    private final WebexMeetingClient webexMeetings;
    private final AgentCommandClient commands;
    private final AgentEvents agentEvents;

    public record JoinResult(AgentJoinResponse response, boolean started) {
    }

    @Transactional
    public JoinResult join(UUID meetingId, Long userId) {
        Participant participant = participantService.requireParticipant(meetingId, userId);
        if (!participant.isMeetingManager()) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }
        Meeting meeting = meetingRepository.findLockedByMeetingId(meetingId)
                .filter(row -> row.getProjectId().equals(participant.getProjectId()))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
        if (meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS) {
            throw new CustomException(ErrorCode.MEETING_ALREADY_ENDED);
        }
        if (ACTIVE.contains(meeting.getAgentStatus())) {
            return new JoinResult(new AgentJoinResponse(meetingId, meeting.getAgentStatus()), false);
        }

        String joinUrl = meeting.getWebexJoinUrl();
        if (joinUrl == null || joinUrl.isBlank()) {
            joinUrl = lookupJoinUrl(userId, meeting.getWebexMeetingId());
            meeting.recordJoinUrl(joinUrl);
        }

        String connectionId = UUID.randomUUID().toString();
        meeting.startAgentConnection(connectionId);
        AgentCommandClient.CommandResult result = commands.send(meetingId, connectionId, "JOIN",
                Map.of("webexMeetingId", meeting.getWebexMeetingId(), "joinDestination", joinUrl));
        if (!result.accepted()) {
            throw new CustomException(ErrorCode.AGENT_JOIN_REJECTED);
        }
        agentEvents.statusChanged(meetingId, AgentStatus.CONNECTING, null);
        return new JoinResult(new AgentJoinResponse(meetingId, AgentStatus.CONNECTING), true);
    }

    private String lookupJoinUrl(Long userId, String webexMeetingId) {
        String token = webexTokens.find(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.WEBEX_REAUTH_REQUIRED));
        try {
            return webexMeetings.getJoinUrl(token, webexMeetingId);
        } catch (WebexMeetingClient.Unauthorized exception) {
            webexTokens.delete(userId);
            throw new CustomException(ErrorCode.WEBEX_REAUTH_REQUIRED);
        } catch (RestClientException exception) {
            // 회의 호스트가 아니거나 Webex 에 없는 회의
            throw new CustomException(ErrorCode.WEBEX_JOIN_URL_UNAVAILABLE);
        }
    }
}
