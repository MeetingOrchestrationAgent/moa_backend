package com.moa.backend.domain.interaction.entity;

import com.moa.backend.domain.interaction.enums.EvidenceSourceType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@Table(name = "interaction_evidence")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InteractionEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // interaction.id 참조
    @Column(name = "interaction_id", nullable = false)
    private Long interactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", length = 30)
    private EvidenceSourceType sourceType;

    // sourceType에 따라 transcript_segment.id 또는 meeting_summary.id 참조
    @Column(name = "source_id")
    private Long sourceId;

    @Column(name = "source_url", columnDefinition = "text")
    private String sourceUrl;
}
