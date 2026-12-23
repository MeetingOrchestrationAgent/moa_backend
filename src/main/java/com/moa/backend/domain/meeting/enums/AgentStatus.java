package com.moa.backend.domain.meeting.enums;

/**
 * AI 봇의 Webex 회의 연결 상태 (API 명세 공통 상태값). 봇이 M02 로 보고하는 값과 같다.
 * 전이: DISCONNECTED → CONNECTING → (LOBBY →) CONNECTED ⇄ RECONNECTING, 어디서든 FAILED·DISCONNECTED 로 끝난다.
 */
public enum AgentStatus {
    DISCONNECTED,
    CONNECTING,
    LOBBY,
    CONNECTED,
    RECONNECTING,
    FAILED
}
