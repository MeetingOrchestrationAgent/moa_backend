package com.moa.backend.domain.meeting.controller;

import com.moa.backend.domain.meeting.dto.CollectionRequest;
import com.moa.backend.domain.meeting.dto.CollectionResponse;
import com.moa.backend.domain.meeting.dto.ConsentRequest;
import com.moa.backend.domain.meeting.dto.ConsentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.UUID;

@Tag(name = "회의 (Meeting)")
public interface MeetingCollectionApi {

    @Operation(
            summary = "음성 수집 동의·거절·철회 (A05)",
            description = """
                    `decision` 은 `ACCEPTED`, `DECLINED`, `REVOKED` 중 하나입니다.
                    거절하거나 철회하면 수집 중이던 회의는 `WAITING_CONSENT` 로 멈춥니다. 다시 동의해도 재개는 회의 관리자가 합니다.
                    수집 상태가 바뀌면 회의 SSE 로 `COLLECTION_STATUS_CHANGED` 이벤트를 보냅니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "반영 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "decision 값 오류")
    @ApiResponse(responseCode = "403", description = "회의 참가자가 아님")
    @ApiResponse(responseCode = "409", description = "MEETING_ALREADY_ENDED: 종료된 회의")
    ConsentResponse decideConsent(UUID meetingId, @Parameter(hidden = true) Long userId, ConsentRequest request);

    @Operation(
            summary = "음성 수집 시작·일시중지·재개 (A06)",
            description = """
                    회의 관리자(`HOST`, `ADMIN`)만 호출합니다. `action` 은 `START`, `PAUSE`, `RESUME` 중 하나입니다.
                    `START` 는 `STOPPED` 에서, `RESUME` 은 `PAUSED`·`WAITING_CONSENT` 에서, `PAUSE` 는 `COLLECTING` 에서 쓸 수 있습니다.
                    이미 목표 상태면 그대로 반환합니다.
                    """
    )
    @ApiResponse(responseCode = "200", description = "반영 완료", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "action 값 오류")
    @ApiResponse(responseCode = "403", description = "회의 관리자가 아님")
    @ApiResponse(responseCode = "409", description = "MEETING_ALREADY_ENDED, AGENT_NOT_CONNECTED, CONSENT_REQUIRED, INVALID_COLLECTION_STATE")
    CollectionResponse controlCollection(UUID meetingId, @Parameter(hidden = true) Long userId, CollectionRequest request);
}
