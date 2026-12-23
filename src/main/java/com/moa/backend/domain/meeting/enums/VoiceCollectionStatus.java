package com.moa.backend.domain.meeting.enums;

/**
 * 음성 수집(전사) 상태 (API 명세 공통 상태값).
 * STOPPED 시작 전, WAITING_CONSENT 미동의 참석자가 있어 대기, COLLECTING 수집 중, PAUSED 관리자가 일시중지.
 */
public enum VoiceCollectionStatus {
    STOPPED,
    WAITING_CONSENT,
    COLLECTING,
    PAUSED
}
