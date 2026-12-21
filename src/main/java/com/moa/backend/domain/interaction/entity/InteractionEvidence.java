package com.moa.backend.domain.interaction.entity;

import com.moa.backend.domain.interaction.enums.EvidenceSourceType;
import io.swagger.v3.oas.annotations.media.Schema;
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
    @Schema(description = "출처 ID")
    private Long id;

    // interaction.id 참조
    @Column(name = "interaction_id", nullable = false)
    @Schema(description = "이 출처를 사용한 대화 ID")
    private Long interactionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", length = 30)
    @Schema(
            description = """
                    출처 유형

                    - `EXTERNAL`: 외부 웹 자료
                    - `SUMMARY`: 회의 요약
                    - `DOCUMENT`: 문서
                    - `TRANSCRIPT`: 회의 발언 기록
                    """
    )
    private EvidenceSourceType sourceType;

    // sourceType에 따라 transcript_segment.id 또는 meeting_summary.id 참조
    @Column(name = "source_id")
    @Schema(
            description = """
                    참조 자료의 ID입니다

                    - 외부 웹 자료이면 `null`입니다.
                    """
    )
    private Long sourceId;

    @Column(name = "source_url", columnDefinition = "text")
    @Schema(
            description = """
                    참고한 웹 주소입니다

                    - 웹 주소가 없으면 `null`입니다.
                    """
    )
    private String sourceUrl;

    public static InteractionEvidence webSource(Long interactionId, String url) {
        InteractionEvidence evidence = new InteractionEvidence();
        evidence.interactionId = interactionId;
        evidence.sourceType = EvidenceSourceType.EXTERNAL;
        evidence.sourceUrl = url;
        return evidence;
    }
}
