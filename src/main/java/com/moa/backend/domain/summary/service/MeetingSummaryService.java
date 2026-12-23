package com.moa.backend.domain.summary.service;

import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.domain.meeting.repository.MeetingRepository;
import com.moa.backend.domain.meeting.service.ParticipantService;
import com.moa.backend.domain.meeting.service.W01Events;
import com.moa.backend.domain.summary.dto.MeetingSummaryContent;
import com.moa.backend.domain.summary.dto.MeetingSummaryResponse;
import com.moa.backend.domain.summary.entity.MeetingSummary;
import com.moa.backend.domain.summary.entity.SummaryStatus;
import com.moa.backend.domain.summary.repository.MeetingSummaryRepository;
import com.moa.backend.domain.transcript.repository.TranscriptSegmentRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MeetingSummaryService {

    private static final Logger log = LoggerFactory.getLogger(MeetingSummaryService.class);
    private static final String STATUS_EVENT = "SUMMARY_STATUS_CHANGED";
    private static final String GENERATION_FAILED = "SUMMARY_GENERATION_FAILED";
    private static final Duration PENDING_TIMEOUT = Duration.ofMinutes(5);
    private static final ClassPathResource SYSTEM_PROMPT = new ClassPathResource("prompts/meeting-summary.md");

    private final MeetingSummaryRepository summaries;
    private final MeetingRepository meetings;
    private final TranscriptSegmentRepository transcripts;
    private final ParticipantService participants;
    private final MeetingSummarySource source;
    private final ObjectProvider<ChatClient.Builder> chatClient;
    private final TransactionTemplate transactions;
    private final W01Events events;

    @Transactional(readOnly = true)
    public MeetingSummaryResponse getSummary(UUID meetingId, Long userId) {
        participants.requireParticipant(meetingId, userId);
        MeetingSummary summary = summaries.findByMeetingId(meetingId).orElse(null);
        if (summary == null) {
            return new MeetingSummaryResponse(SummaryStatus.NOT_REQUESTED, null, null);
        }
        SummaryStatus status = summary.getStatus();
        if (status == SummaryStatus.PENDING && summary.getCreatedAt().plus(PENDING_TIMEOUT).isBefore(Instant.now())) {
            status = SummaryStatus.FAILED;
        }
        return new MeetingSummaryResponse(status,
                status == SummaryStatus.READY ? new MeetingSummaryContent(summary) : null,
                status == SummaryStatus.FAILED ? GENERATION_FAILED : null);
    }

    // 두 종료 경로 모두 회의 행을 잠근 상태에서 호출한다.
    public void requestSummary(UUID meetingId) {
        if (summaries.findByMeetingId(meetingId).isPresent()) {
            return;
        }
        int throughSeq = transcripts.nextSequence(meetingId) - 1;
        MeetingSummary job = summaries.save(new MeetingSummary(meetingId, Instant.now()));
        Long jobId = job.getId();
        events.publish(meetingId, STATUS_EVENT, Map.of("status", SummaryStatus.PENDING));
        W01Events.afterCommit(() -> Thread.startVirtualThread(() -> generate(meetingId, jobId, throughSeq)));
    }

    private void generate(UUID meetingId, Long jobId, int throughSeq) {
        String text = null;
        try {
            String input = transactions.execute(transaction -> {
                Meeting meeting = meetings.findById(meetingId).orElseThrow();
                return source.collect(meeting, throughSeq);
            });
            String result = chatClient.getObject().build().prompt().system(SYSTEM_PROMPT).user(input).call().content();
            if (result != null && !result.isBlank()) {
                text = result.strip();
            }
        } catch (RuntimeException exception) {
            // 예외 메시지에 모델 요청이나 인증 정보가 포함될 수 있다.
            log.warn("회의 요약 생성 실패 (meetingId={}, errorType={})", meetingId, exception.getClass().getSimpleName());
        }
        persistResult(meetingId, jobId, text);
    }

    private void persistResult(UUID meetingId, Long jobId, String text) {
        transactions.executeWithoutResult(transaction -> {
            if (meetings.findLockedByMeetingId(meetingId).isEmpty()) {
                return;
            }
            MeetingSummary job = summaries.findById(jobId).orElse(null);
            if (job == null || job.getStatus() != SummaryStatus.PENDING) {
                return;
            }
            job.finish(text, Instant.now());
            Map<String, Object> payload = text == null
                    ? Map.of("status", SummaryStatus.FAILED, "errorCode", GENERATION_FAILED)
                    : Map.of("status", SummaryStatus.READY, "summaryId", jobId.toString());
            events.publish(meetingId, STATUS_EVENT, payload);
        });
    }
}
