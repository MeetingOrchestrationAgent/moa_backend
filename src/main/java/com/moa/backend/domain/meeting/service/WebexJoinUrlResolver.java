package com.moa.backend.domain.meeting.service;

import com.moa.backend.domain.meeting.entity.Meeting;
import com.moa.backend.global.exception.CustomException;
import com.moa.backend.global.exception.ErrorCode;
import com.moa.backend.global.security.oauth.WebexMeetingClient;
import com.moa.backend.global.security.oauth.WebexTokenStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/**
 * 회의의 Webex 참가 주소(webex_join_url)를 채운다.
 * 저장된 주소가 없으면 요청한 사용자의 Webex 토큰으로 Webex 회의 조회 API 를 불러 주소를 받아 회의에 저장한다.
 * 호출하는 쪽의 트랜잭션 안에서 회의 엔티티를 바꾸므로, 관리 중인(가능하면 잠근) 회의를 넘겨야 한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WebexJoinUrlResolver {

    private final WebexTokenStore webexTokens;
    private final WebexMeetingClient webexMeetings;

    /**
     * 저장된 주소를 돌려주고, 없으면 조회해 저장한 뒤 돌려준다.
     *
     * @throws CustomException WEBEX_REAUTH_REQUIRED (저장된 토큰이 없거나 만료), WEBEX_JOIN_URL_UNAVAILABLE (조회 실패)
     */
    public String resolve(Meeting meeting, Long userId) {
        String saved = meeting.getWebexJoinUrl();
        if (saved != null && !saved.isBlank()) {
            return saved;
        }
        String joinUrl = lookup(userId, lookupMeetingId(meeting));
        meeting.recordJoinUrl(joinUrl);
        return joinUrl;
    }

    /**
     * 회의 등록처럼 주소가 없어도 계속 진행해야 할 때 쓴다. 실패하면 아무것도 저장하지 않고,
     * 나중에 초대 링크나 AI 입장 때 다시 조회한다.
     */
    public void tryResolve(Meeting meeting, Long userId) {
        try {
            resolve(meeting, userId);
        } catch (CustomException | RestClientException exception) {
            log.info("회의 등록 중 Webex 참가 주소를 미리 받지 못함 meetingId={} reason={}",
                    meeting.getMeetingId(), exception.getMessage());
        }
    }

    private String lookup(Long userId, String webexMeetingId) {
        String token = webexTokens.find(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.WEBEX_REAUTH_REQUIRED));
        String joinUrl;
        try {
            joinUrl = webexMeetings.getJoinUrl(token, webexMeetingId);
        } catch (WebexMeetingClient.Unauthorized exception) {
            webexTokens.delete(userId);
            throw new CustomException(ErrorCode.WEBEX_REAUTH_REQUIRED);
        } catch (RestClientException exception) {
            // 회의 호스트가 아니거나 Webex 에 없는 회의. 응답 코드가 없으면 원인을 알 수 없어 로그로 남긴다.
            log.warn("Webex 회의 조회 실패 webexMeetingId={} cause={}", webexMeetingId, exception.getMessage());
            throw new CustomException(ErrorCode.WEBEX_JOIN_URL_UNAVAILABLE);
        }
        if (joinUrl == null || joinUrl.isBlank()) {
            throw new CustomException(ErrorCode.WEBEX_JOIN_URL_UNAVAILABLE);
        }
        return joinUrl;
    }

    /** 예약 회의 ID 를 받지 않은 예전 등록은 webexMeetingId 로 조회한다. */
    private String lookupMeetingId(Meeting meeting) {
        String scheduledMeetingId = meeting.getWebexScheduledMeetingId();
        if (scheduledMeetingId == null || scheduledMeetingId.isBlank()) {
            return meeting.getWebexMeetingId();
        }
        return scheduledMeetingId;
    }
}
