package com.moa.backend.domain.interaction.service;

import com.moa.backend.domain.interaction.dto.InteractionResponse;
import com.moa.backend.domain.interaction.entity.Interaction;
import com.moa.backend.domain.interaction.entity.InteractionEvidence;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.enums.InteractionStatus;
import com.moa.backend.domain.interaction.repository.InteractionEvidenceRepository;
import com.moa.backend.domain.interaction.repository.InteractionRepository;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.entity.Participant;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.ParticipantRole;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.service.MeetingEvents;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CancellationException;

@Slf4j
@Service
@RequiredArgsConstructor
public class InteractionService {

    private final MeetingRepository meetings;
    private final ParticipantService participantService;
    private final InteractionRepository interactions;
    private final InteractionEvidenceRepository evidence;
    private final TransactionTemplate transactions;
    private final GmsChatClient gms;
    private final MeetingEvents meetingEvents;

    public InteractionResponse ask(UUID meeting, Long user, String text) {
        if (text == null || text.isBlank() || text.length() > 4000) {
            throw new CustomException(ErrorCode.INVALID_REQUEST);
        }

        Interaction question = transactions.execute(tx -> registerQuestion(meeting, user, text.strip()));
        Thread.startVirtualThread(() -> generate(question));

        return InteractionResponse.from(question);
    }

    private Interaction registerQuestion(UUID meeting, Long user, String text) {
        Participant member = participantService.requireParticipant(meeting, user);

        // 서버가 달라도 회의당 하나의 질문만 접수하도록 회의 행을 잠근다.
        Meeting lockedMeeting = meetings.findLockedByMeetingId(meeting)
                .orElseThrow(() -> new CustomException(ErrorCode.FORBIDDEN));
        if (lockedMeeting.getMeetingStatus() == MeetingStatus.COMPLETED) {
            throw new CustomException(ErrorCode.MEETING_ALREADY_ENDED);
        }

        if (!gms.configured()) {
            throw new CustomException(ErrorCode.AI_UNAVAILABLE);
        }

        Interaction active = interactions.findFirstByMeetingIdAndStatusOrderByIdDesc(meeting, InteractionStatus.PROCESSING).orElse(null);
        if (active != null) {
            if (!expired(active)) {
                throw new CustomException(ErrorCode.INTERACTION_IN_PROGRESS);
            }

            active.finish(InteractionStatus.FAILED, "GENERATION_TIMEOUT");
        }

        return interactions.save(Interaction.question(meeting, member.getId(), text));
    }

    private boolean expired(Interaction question) {
        return question.getQuestionStartedAt().plusSeconds(180).isBefore(Instant.now());
    }

    private void generate(Interaction question) {
        try {
            meetingEvents.publish(question.getMeetingId(), "INTERACTION_CREATED", InteractionResponse.from(question));
            List<String> urls = gms.answer(question.getQuestionText(), history(question), delta -> append(question, delta));
            finish(question, InteractionStatus.COMPLETED, urls);
        } catch (CancellationException stopped) {
            // 취소된 답변은 다시 완료 처리하지 않는다.
        } catch (RuntimeException failure) {
            log.warn("AI 답변 생성 실패 (interactionId={}): {}", question.getId(), rootMessage(failure));
            finish(question, InteractionStatus.FAILED, List.of());
        }
    }

    private static String rootMessage(Throwable failure) {
        Throwable root = failure;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root == failure ? String.valueOf(failure.getMessage()) : failure.getClass().getSimpleName() + " ← " + root.getMessage();
    }

    private List<Map<String, String>> history(Interaction current) {
        List<Interaction> recent = interactions.findByMeetingIdAndChannelAndIdLessThanOrderByIdDesc(
                current.getMeetingId(), InteractionChannel.CHAT, current.getId(), PageRequest.of(0, 4));

        List<Map<String, String>> messages = new ArrayList<>();
        for (Interaction previous : recent.reversed()) {
            if (previous.getStatus() != InteractionStatus.COMPLETED) {
                continue;
            }

            messages.add(Map.of("role", "user", "content", previous.getQuestionText()));
            messages.add(Map.of("role", "assistant", "content", previous.getAnswerText()));
        }

        return messages;
    }

    private void append(Interaction question, String delta) {
        if (delta.isEmpty()) {
            return;
        }

        Integer offset = transactions.execute(tx -> {
            Interaction current = interactions.findLockedById(question.getId()).orElseThrow();
            if (current.getStatus() != InteractionStatus.PROCESSING) {
                throw new CancellationException();
            }

            int length = current.getAnswerText().length();
            if (expired(current) || length + delta.length() > 32000) {
                throw new IllegalStateException("답변 한도 초과");
            }

            current.appendAnswer(delta);
            return length;
        });

        meetingEvents.publish(question.getMeetingId(), "AI_CHUNK", Map.of("interactionId", question.getId(), "offset", offset, "delta", delta));
    }

    private void finish(Interaction question, InteractionStatus status, List<String> urls) {
        Boolean changed = transactions.execute(tx -> {
            Interaction current = interactions.findLockedById(question.getId()).orElseThrow();
            if (current.getStatus() != InteractionStatus.PROCESSING) {
                return false;
            }

            current.finish(status, status == InteractionStatus.FAILED ? "GENERATION_FAILED" : null);
            List<InteractionEvidence> sources = urls.stream()
                    .map(url -> InteractionEvidence.webSource(current.getId(), url))
                    .toList();
            evidence.saveAll(sources);
            return true;
        });

        if (Boolean.TRUE.equals(changed)) {
            String event = status == InteractionStatus.COMPLETED ? "AI_DONE" : "INTERACTION_FAILED";
            meetingEvents.publish(question.getMeetingId(), event, Map.of("interactionId", question.getId(), "status", status, "sources", urls));
        }
    }

    public InteractionResponse cancel(UUID meeting, Long user, Long id) {
        Participant member = participantService.requireParticipant(meeting, user);

        Interaction result = transactions.execute(tx -> {
            Interaction current = interactions.findLockedById(id)
                    .filter(row -> meeting.equals(row.getMeetingId()) && row.getChannel() == InteractionChannel.CHAT)
                    .orElseThrow(() -> new CustomException(ErrorCode.INTERACTION_NOT_FOUND));

            if (!member.getId().equals(current.getAskedByParticipantId()) && member.getRole() != ParticipantRole.HOST) {
                throw new CustomException(ErrorCode.FORBIDDEN);
            }

            if (current.getStatus() == InteractionStatus.PROCESSING) {
                current.finish(InteractionStatus.CANCELLED, null);
            }
            return current;
        });

        InteractionResponse message = InteractionResponse.from(result);
        if (result.getStatus() == InteractionStatus.CANCELLED) {
            meetingEvents.publish(meeting, "INTERACTION_CANCELED", message);
        }

        return message;
    }
}
