package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.dto.CollectionResponse;
import com.moa.backend.domain.meeting.dto.ConsentResponse;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.ConsentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.repository.ParticipantRepository;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

/**
 * A05 음성 수집 동의와 A06 수집 시작·일시중지·재개.
 * 정책: 수집 대상(활성 프로젝트 멤버인 참가자) 전원이 동의해야 수집한다. 거절·철회·미동의 참가자 입장으로
 * 조건이 깨지면 WAITING_CONSENT 로 멈추고, 조건이 돌아와도 재개는 회의 관리자가 한다.
 */
@Service
@RequiredArgsConstructor
public class MeetingCollectionService {

    private static final Set<ConsentStatus> DECISIONS = Set.of(ConsentStatus.ACCEPTED, ConsentStatus.DECLINED, ConsentStatus.REVOKED);

    private final MeetingRepository meetingRepository;
    private final ParticipantRepository participantRepository;
    private final ParticipantService participantService;
    private final CollectionEvents collectionEvents;
    private final AgentCommandClient commands;

    @Transactional(readOnly = true)
    public boolean consentSatisfied(UUID meetingId) {
        return participantRepository.countUnconsented(meetingId) == 0;
    }

    @Transactional
    public ConsentResponse decideConsent(UUID meetingId, Long userId, String decision) {
        ConsentStatus consent = parse(ConsentStatus.class, decision);
        if (!DECISIONS.contains(consent)) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        Participant participant = participantService.requireParticipant(meetingId, userId);
        Meeting meeting = lockMeeting(meetingId, participant);
        participant.decideConsent(consent);
        participantRepository.flush();

        boolean satisfied = consentSatisfied(meetingId);
        String reason = null;
        if (consent != ConsentStatus.ACCEPTED && meeting.getCollectionStatus() == VoiceCollectionStatus.COLLECTING) {
            meeting.changeCollectionStatus(VoiceCollectionStatus.WAITING_CONSENT);
            reason = consent == ConsentStatus.REVOKED ? "CONSENT_REVOKED" : "CONSENT_DECLINED";
        }
        if (consent != ConsentStatus.ACCEPTED && meeting.getCollectionStatus() == VoiceCollectionStatus.WAITING_CONSENT) {
            commands.stopAudioAfterCommit(meeting);
        }
        collectionEvents.changed(meetingId, meeting.getCollectionStatus(), satisfied, reason);
        return new ConsentResponse(participant.getConsentStatus(), meeting.getCollectionStatus(), satisfied);
    }

    @Transactional
    public CollectionResponse control(UUID meetingId, Long userId, String action) {
        Action requested = parse(Action.class, action);
        Participant participant = participantService.requireParticipant(meetingId, userId);
        if (!participant.isMeetingManager()) {
            throw new CustomException(ErrorCode.FORBIDDEN);
        }

        Meeting meeting = lockMeeting(meetingId, participant);
        VoiceCollectionStatus current = meeting.getCollectionStatus();
        boolean satisfied = consentSatisfied(meetingId);

        VoiceCollectionStatus next = switch (requested) {
            case PAUSE -> {
                if (current == VoiceCollectionStatus.PAUSED) {
                    yield current;
                }
                if (current != VoiceCollectionStatus.COLLECTING) {
                    throw new CustomException(ErrorCode.INVALID_COLLECTION_STATE);
                }
                yield VoiceCollectionStatus.PAUSED;
            }
            case START, RESUME -> {
                if (current == VoiceCollectionStatus.COLLECTING) {
                    yield current;
                }
                boolean allowed = requested == Action.START
                        ? current == VoiceCollectionStatus.STOPPED
                        : current == VoiceCollectionStatus.PAUSED || current == VoiceCollectionStatus.WAITING_CONSENT;
                if (!allowed) {
                    throw new CustomException(ErrorCode.INVALID_COLLECTION_STATE);
                }
                if (meeting.getAgentStatus() != AgentStatus.CONNECTED) {
                    throw new CustomException(ErrorCode.AGENT_NOT_CONNECTED);
                }
                if (!satisfied) {
                    throw new CustomException(ErrorCode.CONSENT_REQUIRED);
                }
                yield VoiceCollectionStatus.COLLECTING;
            }
        };

        if (next != current) {
            meeting.changeCollectionStatus(next);
            if (next == VoiceCollectionStatus.COLLECTING) {
                commands.setAudioForwarding(meeting, true);
            }
            if (next == VoiceCollectionStatus.PAUSED) {
                commands.stopAudioAfterCommit(meeting);
            }
            collectionEvents.changed(meetingId, next, satisfied, null);
        } else if (next == VoiceCollectionStatus.PAUSED) {
            commands.stopAudioAfterCommit(meeting);
        }
        return new CollectionResponse(next, satisfied);
    }

    private Meeting lockMeeting(UUID meetingId, Participant participant) {
        Meeting meeting = meetingRepository.findLockedByMeetingId(meetingId)
                .filter(row -> row.getProjectId().equals(participant.getProjectId()))
                .orElseThrow(() -> new CustomException(ErrorCode.MEETING_NOT_FOUND));
        if (meeting.getMeetingStatus() != MeetingStatus.IN_PROGRESS) {
            throw new CustomException(ErrorCode.MEETING_ALREADY_ENDED);
        }
        return meeting;
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException invalid) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }
    }

    private enum Action {
        START,
        PAUSE,
        RESUME
    }
}
