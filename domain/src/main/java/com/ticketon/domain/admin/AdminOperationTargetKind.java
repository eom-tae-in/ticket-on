package com.ticketon.domain.admin;

/**
 * 관리자 조작의 대상 종류 — 조작 기록이 가리키는 것이 무엇인지(대상 id는 종류마다 따로 매긴다).
 * <p>
 * 종류는 그 조작을 만드는 이슈가 더한다(주최자, 행사, 관객 계정, 예매 등). 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum AdminOperationTargetKind {

    /** 관리자 계정. */
    ADMIN_ACCOUNT,

    /** 주최자 신청서 — 심사받는 주최자는 신청서가 가리킨다. */
    ORGANIZER_APPLICATION,

    /** 소유자 변경 이력 — 소유자를 넘긴 한 건. */
    OWNERSHIP_CHANGE,

    /** 소유자 이전 신청 — 소유자와 연락이 끊겨 운영자가 낸 신청 한 건. */
    OWNERSHIP_CLAIM,

    /** 주최자명 변경 이력 — 소유자가 주최자명을 바꾼 한 건. */
    ORGANIZER_NAME_CHANGE,

    /** 정산 계좌 · 사업자 정보 변경 요청 — 소유자가 낸 요청 한 건. */
    ORGANIZER_CHANGE_REQUEST,

    /** QR 재발행 신청 — 관객이 낸 신청 한 건. */
    QR_REISSUE_REQUEST,

    /** 주최자 취소 이력 — 회차 취소 · 행사 취소 · 공연 중단 한 건. */
    ORGANIZER_CANCELLATION,

    /** 연기 · 장소 변경 신청 — 운영진이 낸 신청 한 건. */
    EVENT_CHANGE_REQUEST,

    /** 행사. */
    EVENT,

    /** 수정 요청 — 관리자가 주최자에게 보낸 한 건. */
    EVENT_CORRECTION_REQUEST,

    /** 주최자 미수금. */
    ORGANIZER_RECEIVABLE,

    /** 주최자. */
    ORGANIZER,

    /** 운영진 로그인. */
    STAFF_ACCOUNT,

    /** 관객 계정. */
    AUDIENCE_ACCOUNT,

    /** 예매 건. */
    BOOKING,

    /** 정식 카테고리. */
    EVENT_CATEGORY,

    /** 광고 메일. */
    MARKETING_MAIL
}
