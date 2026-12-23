package com.moa.backend.global.exception;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    PROJECT_NOT_FOUND(HttpStatus.NOT_FOUND, "PROJECT_NOT_FOUND", "프로젝트를 찾을 수 없습니다."),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "활성 프로젝트 멤버를 찾을 수 없습니다."),
    MEMBER_USER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "가입된 사용자를 찾을 수 없습니다."),
    MEMBER_ALREADY_EXISTS(HttpStatus.CONFLICT, "MEMBER_ALREADY_EXISTS", "이미 참여 중인 멤버입니다."),
    MEMBER_EMAIL_AMBIGUOUS(HttpStatus.CONFLICT, "MEMBER_EMAIL_AMBIGUOUS", "이메일과 일치하는 가입 계정이 여러 개입니다."),
    CANNOT_REMOVE_OWNER(HttpStatus.CONFLICT, "CANNOT_REMOVE_OWNER", "프로젝트 소유자를 제외할 수 없습니다."),

    INTERACTION_IN_PROGRESS(HttpStatus.CONFLICT, "INTERACTION_IN_PROGRESS", "회의에서 답변을 생성하고 있습니다."),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "AI 연결 설정을 확인해주세요."),

    MEETING_NOT_FOUND(HttpStatus.NOT_FOUND, "MEETING_NOT_FOUND", "회의를 찾을 수 없습니다."),
    MEETING_INVITE_NOT_FOUND(HttpStatus.NOT_FOUND, "MEETING_INVITE_NOT_FOUND", "회의 초대 링크를 찾을 수 없습니다."),
    MEETING_INVITE_EXPIRED(HttpStatus.GONE, "MEETING_INVITE_EXPIRED", "회의 초대 링크가 만료되었습니다."),
    WEBEX_JOIN_URL_UNAVAILABLE(HttpStatus.CONFLICT, "WEBEX_JOIN_URL_UNAVAILABLE", "사용 가능한 Webex 참가 주소가 없습니다."),
    PROJECT_JOIN_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "PROJECT_JOIN_REQUEST_NOT_FOUND", "프로젝트 참여 요청을 찾을 수 없습니다."),
    PROJECT_JOIN_REQUEST_ALREADY_DECIDED(HttpStatus.CONFLICT, "PROJECT_JOIN_REQUEST_ALREADY_DECIDED", "이미 처리된 프로젝트 참여 요청입니다."),
    PARTICIPANT_NOT_FOUND(HttpStatus.NOT_FOUND, "PARTICIPANT_NOT_FOUND", "회의 참가자를 찾을 수 없습니다."),
    MEETING_ALREADY_ENDED(HttpStatus.CONFLICT, "MEETING_ALREADY_ENDED", "이미 종료된 회의입니다."),
    MEETING_EXISTS(HttpStatus.CONFLICT, "MEETING_EXISTS", "이미 등록된 Webex 회의입니다."),
    AGENT_NOT_CONNECTED(HttpStatus.CONFLICT, "AGENT_NOT_CONNECTED", "AI 가 회의에 연결된 뒤 수집할 수 있습니다."),
    CONSENT_REQUIRED(HttpStatus.CONFLICT, "CONSENT_REQUIRED", "모든 참석자가 동의해야 수집할 수 있습니다."),
    INVALID_COLLECTION_STATE(HttpStatus.CONFLICT, "INVALID_COLLECTION_STATE", "지금 수집 상태에서는 할 수 없는 요청입니다."),
    WEBEX_REAUTH_REQUIRED(HttpStatus.CONFLICT, "WEBEX_REAUTH_REQUIRED", "Webex 회의 정보를 읽으려면 다시 로그인해야 합니다."),
    AGENT_JOIN_REJECTED(HttpStatus.CONFLICT, "AGENT_JOIN_REJECTED", "AI 봇이 입장 요청을 거절했습니다."),
    BOT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "BOT_UNAVAILABLE", "AI 봇 서비스에 연결할 수 없습니다."),
    INTERACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "INTERACTION_NOT_FOUND", "해당 회의의 문답을 찾을 수 없습니다."),

    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "요청 형식이 올바르지 않습니다."),
    REQUIRED_AGREEMENT_MISSING(HttpStatus.BAD_REQUEST, "REQUIRED_AGREEMENT_MISSING", "필수 약관에 동의해야 합니다."),
    INVALID_INVITE_CODE(HttpStatus.BAD_REQUEST, "INVALID_INVITE_CODE", "유효하지 않은 초대 코드입니다."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "인증이 필요합니다."),
    JWT_NOT_VALID(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "토큰이 유효하지 않거나 만료되었습니다."),
    INVALID_LOGIN_TICKET(HttpStatus.UNAUTHORIZED, "INVALID_LOGIN_TICKET", "로그인 티켓이 유효하지 않거나 만료되었습니다."),
    INVALID_OAUTH_CALLBACK(HttpStatus.UNAUTHORIZED, "INVALID_OAUTH_CALLBACK", "유효하지 않은 로그인 콜백입니다."),
    WEBEX_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "WEBEX_LOGIN_FAILED", "Webex 로그인에 실패했습니다."),
    USER_NOT_FOUND(HttpStatus.UNAUTHORIZED, "USER_NOT_FOUND", "인증된 사용자 정보를 찾을 수 없습니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "FORBIDDEN", "요청을 수행할 권한이 없습니다."),
    AUTH_STORE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AUTH_STORE_UNAVAILABLE", "인증 저장소를 사용할 수 없습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
