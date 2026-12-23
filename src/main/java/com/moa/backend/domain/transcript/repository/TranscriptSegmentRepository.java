package com.moa.backend.domain.transcript.repository;

import com.moa.backend.domain.transcript.entity.TranscriptSegment;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TranscriptSegmentRepository extends JpaRepository<TranscriptSegment, Long> {

    List<TranscriptSegment> findByMeetingIdAndSeqLessThanEqualOrderBySeqAsc(UUID meetingId, int throughSeq);

    List<TranscriptSegment> findByMeetingIdAndSeqGreaterThanOrderBySeqAsc(UUID meetingId, int afterSeq, Pageable page);

    @Query("""
            select segment from TranscriptSegment segment
            where segment.meetingId = :meetingId
                and (:cursorId = 0
                    or (:dated = true and (segment.startedAt > :startedAt
                        or (segment.startedAt = :startedAt and segment.id > :cursorId)
                        or segment.startedAt is null))
                    or (:dated = false and segment.startedAt is null and segment.id > :cursorId))
            order by segment.startedAt asc nulls last, segment.id asc
            """)
    List<TranscriptSegment> findChronologically(UUID meetingId, Instant startedAt, long cursorId, boolean dated, Pageable page);

    @Query("""
            select count(segment) > 0 from TranscriptSegment segment
            where segment.meetingId = :meetingId
                and (segment.eventId = :eventId or segment.utteranceId = :utteranceId)
            """)
    boolean existsReport(UUID meetingId, String eventId, String utteranceId);

    @Query("select coalesce(max(segment.seq), 0) + 1 from TranscriptSegment segment where segment.meetingId = :meetingId")
    int nextSequence(UUID meetingId);
}
