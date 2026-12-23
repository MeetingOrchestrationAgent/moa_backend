package com.moa.backend.domain.transcript.dto;

import lombok.Getter;

import java.util.List;

@Getter
public final class TranscriptSegmentListResponse {

    private final List<TranscriptSegmentResponse> items;
    private final String nextCursor;
    private final Integer nextAfterSeq;

    public TranscriptSegmentListResponse(List<TranscriptSegmentResponse> items, String nextCursor, Integer nextAfterSeq) {
        this.items = items;
        this.nextCursor = nextCursor;
        this.nextAfterSeq = nextAfterSeq;
    }
}
