package com.ticketon.domain.invitation;

import com.ticketon.domain.error.ErrorCode;

/** 초대권 오류 코드. 문서에 문구가 없는 것은 문구도 여기서 정했다. */
public enum InvitationErrorCode implements ErrorCode {

    /** 작성 중인 행사 — 검증을 통과하기 전이라 도면 · 회차가 미완성일 수 있다(docs/09). */
    DRAFT_EVENT_NOT_INVITABLE("판매를 시작한 뒤부터 초대권을 발권할 수 있습니다."),

    /** 판매 대기의 발권은 수정 제한이 걸린다는 확인을 받는다(docs/09). */
    INVITATION_CONFIRMATION_REQUIRED("초대권을 발권하면 예매가 열린 것과 같은 수정 제한이 걸립니다."),

    /** 회차가 끝났거나 취소됐다 — 발권과 회수의 기한이 같다(docs/09). */
    SESSION_NOT_INVITABLE("이미 끝났거나 취소된 회차의 초대권은 발권하거나 회수할 수 없습니다."),

    /** 한 사람이 같은 날 두 회차에 들어갈 수 없다. */
    ONE_SESSION_PER_DATE("같은 날짜에서는 회차를 하나만 고를 수 있습니다."),

    /** 지정석 여러 날은 날마다 다른 자리가 될 수 있어 묶지 않는다(docs/14). */
    SEATS_NEED_SINGLE_SESSION("좌석이 있는 초대권은 회차를 하나만 고를 수 있습니다."),

    /** 꺼진 자리이거나 구역을 정하지 않은 좌석. */
    SEAT_NOT_INVITABLE("초대권을 걸 수 없는 좌석입니다. 구역을 정한 좌석을 골라 주세요."),

    /** 좌석은 좌석 번호로, 수량형은 인원으로 정한다. */
    ZONE_NOT_INVITABLE_BY_COUNT("좌석이 있는 구역은 좌석을 골라 주세요."),

    /** 문자 · 이메일은 연락처를 넣었을 때만 된다(docs/09 "전달 수단"). */
    CONTACT_REQUIRED_FOR_DELIVERY("고른 전달 수단으로 보낼 연락처를 적어 주세요."),

    /** 회수할 티켓이 없다. */
    INVITATION_ALREADY_RECALLED("이미 회수한 초대권입니다."),

    INVITATION_NOT_FOUND("초대권을 찾을 수 없습니다."),

    DIRECT_NOTICE_NOT_FOUND("직접 알려야 할 초대권을 찾을 수 없습니다.");

    private final String message;

    InvitationErrorCode(String message) {
        this.message = message;
    }

    @Override
    public String message() {
        return message;
    }
}
