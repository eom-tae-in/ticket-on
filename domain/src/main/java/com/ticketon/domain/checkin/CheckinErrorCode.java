package com.ticketon.domain.checkin;

import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.policy.ProposedPolicy;

/** 검표 도메인의 오류 코드. 문구는 화면에 그대로 나간다. */
public enum CheckinErrorCode implements ErrorCode {

    /** 행사마다 검표 계정은 하나다(docs/01 "검표 계정"). */
    CHECKIN_ACCOUNT_ALREADY_ISSUED("이미 검표 계정이 있습니다. 비밀번호를 잊었으면 재발급해 주세요."),

    CHECKIN_ACCOUNT_NOT_ISSUED("아직 검표 계정이 없습니다. 먼저 만들어 주세요."),

    /** 공연 당일의 재발급은 한 번 더 확인한다(docs/01 "검표 계정"). */
    CHECKIN_DISCONNECT_NOT_CONFIRMED("오늘 공연이 있습니다. 재발급하면 로그인된 태블릿이 전부 끊깁니다."),

    /** 없는 아이디와 틀린 비밀번호를 나누지 않는다. */
    CHECKIN_LOGIN_FAILED("검표 아이디 또는 비밀번호가 올바르지 않습니다."),

    /** 마지막 회차가 끝났다(docs/01 "검표 계정 — 수명"). 로그인해 있던 기기도 같은 답을 받는다. */
    CHECKIN_CLOSED("행사가 끝나 검표가 닫혔습니다."),

    /** 운영진이 검표할 행사를 고르지 않았다. */
    CHECKIN_EVENT_NOT_CHOSEN("검표할 행사를 먼저 골라 주세요."),

    /** 검표 계정은 자기 행사만 검표한다. */
    CHECKIN_EVENT_FIXED("검표 계정으로 로그인되어 있어 다른 행사를 열 수 없습니다. 검표 화면에서 로그아웃한 뒤 다시 열어 주세요."),

    /** 입구를 고르지 않았거나, 고른 입구를 운영진이 지웠다. */
    CHECKIN_ENTRANCE_NOT_CHOSEN("검표할 입구를 먼저 골라 주세요."),

    /** 들여보낼지는 주최자가 정한다. 검표 계정은 할 수 없다(docs/10 "그래도 못 찾으면 — 현장 판단"). */
    TICKETLESS_ENTRY_STAFF_ONLY("티켓 없이 입장 처리는 운영진만 할 수 있습니다. 현장 책임자를 불러 주세요."),

    TICKETLESS_ENTRY_NO_SESSION_TODAY("오늘 입장할 회차가 없습니다."),

    TICKETLESS_ENTRY_HEAD_COUNT_OUT_OF_RANGE("한 번에 1명부터 " + ProposedPolicy.TICKETLESS_ENTRY_MAX_HEAD_COUNT + "명까지 처리할 수 있습니다."),

    TICKETLESS_ENTRY_REASON_REQUIRED("사유를 " + ProposedPolicy.TICKETLESS_ENTRY_REASON_MAX_LENGTH + "자 안으로 적어 주세요.");

    private final String message;

    CheckinErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
