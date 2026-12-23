package com.moa.backend.domain.summary.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Table(name = "meeting_summary", uniqueConstraints = @UniqueConstraint(columnNames = {"meeting_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MeetingSummary {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // meeting.meeting_id 참조
    @Column(name = "meeting_id", nullable = false)
    private UUID meetingId;

    @Column(name = "summary", columnDefinition = "text")
    private String summary;

    @Column(name = "created_at")
    private Instant createdAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 30)
    private SummaryStatus status;

    @Column(name = "embedding", columnDefinition = "text")
    private String embedding;

    @Column(name = "embedding_model", length = 100)
    private String embeddingModel;

    public MeetingSummary(UUID meetingId, Instant requestedAt) {
        this.meetingId = meetingId;
        createdAt = requestedAt;
        status = SummaryStatus.PENDING;
    }

    public SummaryStatus getStatus() {
        return status == null ? SummaryStatus.READY : status;
    }

    public void finish(String text, Instant finishedAt) {
        summary = text;
        createdAt = finishedAt;
        status = text == null ? SummaryStatus.FAILED : SummaryStatus.READY;
    }
}
