package com.moa.backend.domain.summary.service;

import com.moa.backend.domain.interaction.entity.Interaction;
import com.moa.backend.domain.interaction.entity.InteractionEvidence;
import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.enums.InteractionStatus;
import com.moa.backend.domain.interaction.repository.InteractionEvidenceRepository;
import com.moa.backend.domain.interaction.repository.InteractionRepository;
import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.transcript.entity.TranscriptSegment;
import com.moa.backend.domain.transcript.enums.TranscriptStatus;
import com.moa.backend.domain.transcript.enums.TranscriptType;
import com.moa.backend.domain.transcript.repository.TranscriptSegmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class MeetingSummarySource {

    private final TranscriptSegmentRepository transcripts;
    private final InteractionRepository interactions;
    private final InteractionEvidenceRepository evidence;

    public String collect(Meeting meeting, int throughSeq) {
        StringBuilder input = new StringBuilder();
        input.append("회의명: ").append(meeting.getTitle())
                .append("\n시작: ").append(meeting.getStartedAt())
                .append("\n종료: ").append(meeting.getEndedAt())
                .append("\n\n[확정 전사와 수집 구간]\n");
        for (TranscriptSegment segment : transcripts.findByMeetingIdAndSeqLessThanEqualOrderBySeqAsc(
                meeting.getMeetingId(), throughSeq)) {
            appendSegment(input, segment);
        }
        input.append("\n[회의 참가자가 공유하는 채팅]\n");
        appendSharedChats(input, meeting);
        return input.toString();
    }

    private void appendSegment(StringBuilder input, TranscriptSegment segment) {
        TranscriptStatus status = segment.getTranscriptStatus();
        if (status == TranscriptStatus.PAUSED || status == TranscriptStatus.AUDIO_GAP) {
            input.append("수집 공백 ").append(segment.getStartedAt()).append(" ~ ").append(segment.getEndedAt()).append('\n');
        } else if (status == TranscriptStatus.ACTIVE && segment.getTranscriptType() == TranscriptType.MEETING_SPEECH
                && segment.getText() != null) {
            input.append("전사 #").append(segment.getSeq()).append(" ").append(segment.getStartedAt()).append(" ")
                    .append(segment.getSpeakerDisplayName() == null ? "화자 미상" : segment.getSpeakerDisplayName())
                    .append(": ").append(segment.getText()).append('\n');
        }
    }

    private void appendSharedChats(StringBuilder input, Meeting meeting) {
        // 현재 A14와 A15가 회의 참가자 전체에 공개하는 CHAT만 사용한다.
        List<Interaction> chats = interactions.findByMeetingIdAndChannelOrderByIdAsc(meeting.getMeetingId(), InteractionChannel.CHAT);
        if (chats.isEmpty()) {
            return;
        }
        List<Long> completedIds = chats.stream().filter(chat -> chat.getStatus() == InteractionStatus.COMPLETED)
                .map(Interaction::getId).toList();
        Map<Long, List<InteractionEvidence>> evidenceByChat = completedIds.isEmpty() ? Map.of()
                : evidence.findByInteractionIdInOrderById(completedIds).stream()
                        .collect(Collectors.groupingBy(InteractionEvidence::getInteractionId));
        for (Interaction chat : chats) {
            input.append("문답 #").append(chat.getId()).append(" 질문: ").append(chat.getQuestionText()).append('\n');
            if (chat.getStatus() != InteractionStatus.COMPLETED) {
                continue;
            }
            input.append("AI 답변: ").append(chat.getAnswerText()).append('\n');
            for (InteractionEvidence source : evidenceByChat.getOrDefault(chat.getId(), List.of())) {
                input.append("근거 ").append(source.getSourceType()).append(": ")
                        .append(source.getSourceUrl() == null ? source.getSourceId() : source.getSourceUrl()).append('\n');
            }
        }
    }
}
