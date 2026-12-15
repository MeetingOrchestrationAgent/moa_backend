package com.moa.backend.domain.summary.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnTransformer;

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

    @Column(name = "embedding", columnDefinition = "vector")
    @ColumnTransformer(read = "cast(embedding as text)", write = "cast(? as vector)")
    private String embedding;

    @Column(name = "embedding_model", length = 100)
    private String embeddingModel;
}
