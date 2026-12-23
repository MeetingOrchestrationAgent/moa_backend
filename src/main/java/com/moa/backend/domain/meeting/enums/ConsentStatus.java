package com.moa.backend.domain.meeting.enums;

/** 참가자의 음성 수집 동의 상태. 최초 미동의(PENDING)와 동의 후 철회(REVOKED)를 구분한다. */
public enum ConsentStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    REVOKED
}
