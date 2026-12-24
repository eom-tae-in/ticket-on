package com.ticketon.domain.eventchange;

import com.ticketon.domain.error.ErrorCode;

/** 행사 변경 · 취소의 오류 코드. 문구는 화면에 그대로 나간다. */
public enum EventChangeErrorCode implements ErrorCode {

    /** 이미 시작한 회차를 취소하려 했다(docs/04 "회차 취소"). */
    SESSION_ALREADY_STARTED("이미 시작한 회차는 취소하거나 옮길 수 없습니다. 도중에 멈췄다면 공연 중단 처리를 이용해 주세요."),

    /** 이미 취소한 회차다. */
    SESSION_ALREADY_CANCELLED("이미 취소된 회차입니다."),

    /** 시작하지 않은 회차가 하나도 없다(docs/04 "행사 취소"). */
    NO_SESSION_TO_CANCEL("모든 회차가 이미 시작해 취소할 회차가 없습니다."),

    /** 확인하려고 적은 행사명이 다르다. */
    EVENT_TITLE_MISMATCH("행사명이 일치하지 않습니다. 행사명을 그대로 입력해 주세요."),

    /** 불가항력을 고르고 까닭을 적지 않았다 — 관리자가 확인할 것이 없다. */
    FORCE_MAJEURE_EXPLANATION_REQUIRED("불가항력이라면 어떤 일이 있었는지 적어 주세요. 관리자가 확인할 때 봅니다."),

    /** 없는 취소 처리다. */
    CANCELLATION_NOT_FOUND("찾을 수 없는 취소 처리입니다."),

    /** 배상을 이미 정했거나 보류한 배상이 없다. */
    COMPENSATION_ALREADY_DECIDED("이미 처리한 불가항력 확인입니다."),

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

    /** 회차형은 시작 전, 종일형은 그날 운영 종료 전까지 알린다(docs/04 "수정이 아닌 조치"). */
    PERFORMER_CHANGE_CLOSED("이미 시작했거나 끝난 회차의 출연자 변경은 알릴 수 없습니다."),

    /** 출연 칸이 있는 회차인데 바뀐 출연을 적지 않았다(docs/02 "출연 (선택)"). */
    CHANGED_PERFORMERS_REQUIRED("이 회차의 출연 칸을 바뀐 내용으로 적어 주세요."),

    /** 지연 환급은 입장한 티켓에만 한다(docs/08 "공연 지연"). */
    NO_ENTERED_TICKET("이 회차에 입장한 티켓이 없어 환급할 대상이 없습니다."),

    /** 행사가 끝난 지 30일이 지났다 — 대상을 정하는 입장 기록이 지워졌다. */
    DELAY_HANDLING_CLOSED("행사가 끝난 뒤 30일이 지나 공연 지연을 처리할 수 없습니다."),

    /** 옮길 날짜와 시각이 지금과 같다. */
    SESSION_MOVE_SAME_AS_CURRENT("지금과 다른 날짜나 시각을 입력해 주세요."),

    /** 옮길 날짜와 시각이 이미 지났다 — 신청할 때와 승인할 때 모두 본다. */
    SESSION_MOVE_IN_PAST("새 일시는 지금보다 뒤여야 합니다."),

    /** 그 회차의 연기나 행사의 장소 변경이 이미 승인을 기다린다. */
    CHANGE_REQUEST_ALREADY_PENDING("이미 관리자의 승인을 기다리는 신청이 있습니다. 바꾸려면 먼저 신청을 취소해 주세요."),

    /** 새 장소가 지금과 같다. */
    VENUE_SAME_AS_CURRENT("지금과 다른 장소를 입력해 주세요."),

    /** 예매가 열리기 전이고 초대권도 없다 — 승인 없이 바로 고친다(docs/04 "상태별로 할 수 있는 것"). */
    VENUE_CHANGE_NEEDS_NO_APPROVAL("아직 예매나 초대권이 없어 승인 없이 바꿀 수 있습니다. 기본 정보에서 장소를 고쳐 주세요."),

    /** 남은 회차가 없어 옮길 공연이 없다. */
    NO_SESSION_TO_CHANGE("앞으로 열릴 회차가 없습니다."),

    CHANGE_REQUEST_NOT_FOUND("변경 신청을 찾을 수 없습니다."),

    /** 이미 승인 · 반려 · 취소했다. */
    FLOOR_PLAN_CHANGE_CLOSED("첫 회차가 시작된 뒤에는 좌석 배치를 바꿀 수 없습니다. 배치가 다른 곳으로 옮겨야 하면 남은 회차를 취소하고 새 행사로 열어 주세요."),
    NEW_FLOOR_PLAN_REQUIRED("새 장소의 좌석 배치도를 먼저 그려 주세요."),
    NEW_FLOOR_PLAN_ZONES_DIFFER("새 배치도의 구역은 이름, 가격, 정원이 지금과 같아야 합니다."),
    NEW_FLOOR_PLAN_SHORT_OF_SEATS("새 배치도에 자리가 모자란 구역이 있습니다. 구역을 다시 나누거나 회차를 취소해 주세요."),
    REASSIGNED_SEAT_NOT_USABLE("고른 좌석 가운데 쓸 수 없는 자리가 있습니다. 새로 고친 뒤 다시 정해 주세요."),
    NEW_FLOOR_PLAN_EDITED("신청한 뒤에 배치도가 바뀌었습니다. 반려하고 다시 신청받아 주세요."),
    CHANGE_REQUEST_ALREADY_CLOSED("이미 처리했거나 취소한 신청입니다.");

    private final String message;

    EventChangeErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
