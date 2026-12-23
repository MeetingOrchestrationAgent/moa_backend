package com.moa.backend.domain.meeting.entity;

import com.moa.backend.domain.meeting.enums.AgentStatus;
import com.moa.backend.domain.meeting.enums.MeetingStatus;
import com.moa.backend.domain.meeting.enums.VoiceCollectionStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Getter
@Table(name = "meeting", uniqueConstraints = @UniqueConstraint(columnNames = {"webex_meeting_id"}))
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meeting {

    private static final Duration TRANSCRIPT_RETENTION = Duration.ofDays(30);

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "meeting_id")
    private UUID meetingId;

    // project.id 참조
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "webex_meeting_id")
    private String webexMeetingId;

    @Column(name = "webex_join_url", columnDefinition = "text")
    private String webexJoinUrl;

    // webex_meeting_id 는 회의를 시작할 때마다 바뀌는 instanceId 라 Webex 회의 조회 API 가 받지 않는다.
    @Column(name = "webex_scheduled_meeting_id")
    private String webexScheduledMeetingId;

    @Column(name = "title", length = 100)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_status", length = 30)
    private MeetingStatus meetingStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "agent_status", length = 30)
    private AgentStatus agentStatus;

    // null 은 기존 행으로 STOPPED 와 같다.
    @Enumerated(EnumType.STRING)
    @Column(name = "collection_status", length = 30)
    private VoiceCollectionStatus collectionStatus;

    // 지금 봇 연결의 ID. A04 입장 명령마다 새로 만들고, M02 보고가 이 연결의 것인지 가린다.
    @Column(name = "agent_connection_id", length = 64)
    private String agentConnectionId;

    @Column(name = "processing_epoch")
    private Long processingEpoch;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "raw_transcript_delete_at")
    private Instant rawTranscriptDeleteAt;

    public void complete(Instant completedAt) {
        if (meetingStatus == MeetingStatus.COMPLETED) {
            return;
        }

        meetingStatus = MeetingStatus.COMPLETED;
        changeCollectionStatus(VoiceCollectionStatus.STOPPED);
        // PostgreSQL의 저장 정밀도에 맞춰 최초 응답과 재요청의 종료 시각을 일치시킨다.
        endedAt = completedAt.truncatedTo(ChronoUnit.MICROS);
        rawTranscriptDeleteAt = endedAt.plus(TRANSCRIPT_RETENTION);
    }

    /** 처음 시작한 시각만 남긴다. 기록했으면 true */
    public boolean recordStart(Instant at) {
        if (startedAt != null) {
            return false;
        }
        startedAt = at.truncatedTo(ChronoUnit.MICROS);
        return true;
    }

    public void recordJoinUrl(String joinUrl) {
        webexJoinUrl = joinUrl;
    }

    /** A04. 새 봇 연결을 시작한다. 이전 연결의 M02 보고는 이후 무시된다. */
    public void startAgentConnection(String connectionId) {
        agentConnectionId = connectionId;
        agentStatus = AgentStatus.CONNECTING;
    }

    public void changeAgentStatus(AgentStatus status) {
        agentStatus = status;
    }

    public VoiceCollectionStatus getCollectionStatus() {
        return collectionStatus == null ? VoiceCollectionStatus.STOPPED : collectionStatus;
    }

    public void changeCollectionStatus(VoiceCollectionStatus status) {
        if ((getCollectionStatus() == VoiceCollectionStatus.COLLECTING) != (status == VoiceCollectionStatus.COLLECTING)) {
            long previous = processingEpoch == null ? 0 : processingEpoch;
            processingEpoch = Math.max(System.currentTimeMillis(), previous + 1);
        }
        collectionStatus = status;
    }
}
