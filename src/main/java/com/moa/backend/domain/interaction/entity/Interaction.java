package com.moa.backend.domain.interaction.entity;

import com.moa.backend.domain.interaction.enums.InteractionChannel;
import com.moa.backend.domain.interaction.enums.InteractionStatus;
import com.moa.backend.domain.interaction.enums.InvocationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "interaction")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Interaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // meeting.meeting_id 참조
    @Column(name = "meeting_id", nullable = false)
    private UUID meetingId;

    // participant.id 참조
    @Column(name = "asked_by")
    private Long askedByParticipantId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", length = 30)
    private InteractionChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "invocation_type", length = 30)
    private InvocationType invocationType;

    @Column(name = "question_text", columnDefinition = "text")
    private String questionText;

    @Column(name = "answer_text", columnDefinition = "text")
    private String answerText;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30)
    private InteractionStatus status;

    @Column(name = "question_started_at")
    private Instant questionStartedAt;

    @Column(name = "question_ended_at")
    private Instant questionEndedAt;

    @Column(name = "response_started_at")
    private Instant responseStartedAt;

    @Column(name = "response_ended_at")
    private Instant responseEndedAt;

    @Column(name = "fail_reason", columnDefinition = "text")
    private String failReason;

    public static Interaction question(UUID meetingId, Long participantId, String text) {
        Interaction question = new Interaction();
        question.meetingId = meetingId;
        question.askedByParticipantId = participantId;
        question.questionText = text;
        question.questionStartedAt = Instant.now();
        question.questionEndedAt = question.questionStartedAt;
        question.channel = InteractionChannel.CHAT;
        question.invocationType = InvocationType.CHAT;
        question.answerText = "";
        question.status = InteractionStatus.PROCESSING;
        return question;
    }

    public void appendAnswer(String delta) {
        if (responseStartedAt == null) {
            responseStartedAt = Instant.now();
        }
        answerText += delta;
    }

    public void finish(InteractionStatus result, String reason) {
        status = result;
        failReason = reason;
        responseEndedAt = Instant.now();
    }
}
