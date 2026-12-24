package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.ErrorCode;

/** 행사 변경 · 취소의 오류 코드. 문구는 화면에 그대로 나간다. */
public enum EventChangeErrorCode implements ErrorCode {

    /** 이미 시작한 회차를 취소하려 했다(docs/04 "회차 취소"). */
    SESSION_ALREADY_STARTED("이미 시작한 회차는 취소할 수 없습니다. 도중에 멈췄다면 공연 중단 처리를 이용해 주세요."),

    /** 이미 취소한 회차다. */
    SESSION_ALREADY_CANCELLED("이미 취소된 회차입니다."),

    /** 시작하지 않은 회차가 하나도 없다(docs/04 "행사 취소"). */
    NO_SESSION_TO_CANCEL("모든 회차가 이미 시작해 취소할 회차가 없습니다."),

    /** 확인하려고 적은 행사명이 다르다. */
    EVENT_TITLE_MISMATCH("행사명이 일치하지 않습니다. 행사명을 그대로 입력해 주세요."),

    /** 확인 화면을 본 뒤 예매자 수가 바뀌었다 — 바뀐 숫자를 보고 다시 정한다. */
    CANCELLATION_IMPACT_CHANGED("그사이 예매 상황이 바뀌었습니다. 바뀐 내용을 확인한 뒤 다시 진행해 주세요."),

    /** 아직 시작하지 않은 회차의 중단 · 지연을 처리하려 했다. */
    SESSION_NOT_STARTED("아직 시작하지 않은 회차입니다."),

    /** 정산을 마친 행사다 — 돈을 다시 움직이지 않는다. */
    EVENT_ALREADY_SETTLED("정산이 끝난 행사는 처리할 수 없습니다."),

    /** 종료 시각이 없어 예정 공연 시간을 알 수 없다. */
    SESSION_END_TIME_REQUIRED("회차의 종료 시각이 없어 예정 공연 시간을 알 수 없습니다. 종료 시각을 먼저 입력해 주세요."),

    /** 멈춘 시각이 공연 시간 밖이거나 아직 오지 않은 시각이다. */
    STOPPED_TIME_OUT_OF_RANGE("멈춘 시각은 회차가 시작한 뒤부터 지금까지의 시각으로 입력해 주세요."),

    /** 절반을 넘게 공연한 뒤 멈췄다 — 기준이 없어 처리하지 않는다(docs/08 "공연 중단"). */
    INTERRUPTION_AFTER_HALF("예정된 공연 시간의 절반을 넘게 진행한 회차는 공연 중단 처리 대상이 아닙니다."),

    /** 그 회차의 중단을 이미 처리했다. */
    INTERRUPTION_ALREADY_HANDLED("이미 공연 중단으로 처리한 회차입니다."),

    /** 30분보다 덜 늦었다(docs/08 "공연 지연"). */
    DELAY_TOO_SHORT("예정보다 30분 이상 늦게 시작한 회차만 처리합니다."),

    /** 실제 시작 시각이 아직 오지 않았거나 회차가 끝난 뒤다. */
    ACTUAL_START_OUT_OF_RANGE("실제 시작 시각은 회차 시작 시각부터 지금까지의 시각으로 입력해 주세요."),

    /** 그 회차의 지연을 이미 처리했다. */
    DELAY_ALREADY_HANDLED("이미 공연 지연을 처리한 회차입니다."),

    /** 행사가 끝난 지 30일이 지났다 — 대상을 정하는 입장 기록이 지워졌다. */
    DELAY_HANDLING_CLOSED("행사가 끝난 뒤 30일이 지나 공연 지연을 처리할 수 없습니다.");

    private final String message;

    EventChangeErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
