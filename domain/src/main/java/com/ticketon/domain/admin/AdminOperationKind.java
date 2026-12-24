package com.ticketon.domain.admin;

/**
 * 관리자 조작 종류 — 조작 기록의 "무엇을"(docs/01 "관리자 2등급 — 모든 조작에 '누가 언제 무엇을'을 기록").
 * <p>
 * 조작마다 대상 종류가 하나로 정해져 있다({@link #targetKind()}). 기록이 조작과 다른 종류의 대상을 가리키지 않게 종류가 대상 종류를 정한다.
 * 조작은 그 기능을 만드는 이슈가 더한다(심사, 정지, 페이지 내리기 등). 이 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum AdminOperationKind {

    /** 관리자 계정 발급 — 최고 관리자만(docs/01 "관리자 2등급"). 대상은 발급한 관리자 계정이다. */
    ISSUE_ADMIN_ACCOUNT(AdminOperationTargetKind.ADMIN_ACCOUNT),

    /** 주최자 신청 승인 — 주최자가 활동이 되고 신청한 사람이 소유자가 된다(docs/01 "주최자 신청과 승인"). 대상은 승인한 신청서다. */
    APPROVE_ORGANIZER_APPLICATION(AdminOperationTargetKind.ORGANIZER_APPLICATION),

    /** 주최자 신청 반려 — 사유를 반드시 남긴다(docs/01 "반려"). 대상은 반려한 신청서다. */
    REJECT_ORGANIZER_APPLICATION(AdminOperationTargetKind.ORGANIZER_APPLICATION),

    /** 소유자 변경 사후 확인 — 처리 목록에서 빠진다(docs/12 "소유자가 바뀌면 관리자에게도 알립니다"). 대상은 확인한 소유자 변경 이력이다. */
    CONFIRM_OWNERSHIP_CHANGE(AdminOperationTargetKind.OWNERSHIP_CHANGE),

    /**
     * 소유자 이전 신청 승인 — 신청한 운영자가 소유자가 되고 신청 때의 소유자는 운영자로 남는다(docs/01 "소유자와 연락이 끊긴 경우",
     * docs/11 "대표가 바뀔 때"). 대상은 승인한 신청이다.
     */
    APPROVE_OWNERSHIP_CLAIM(AdminOperationTargetKind.OWNERSHIP_CLAIM),

    /** 소유자 이전 신청 반려 — 사유를 남긴다. 소유자는 그대로다. 대상은 반려한 신청이다. */
    REJECT_OWNERSHIP_CLAIM(AdminOperationTargetKind.OWNERSHIP_CLAIM),

    /**
     * 주최자명 변경 사후 확인 — 처리 목록에서 빠진다(docs/12 "관리자 대상 — 주최자명 변경 (사후 확인용)"). 이름은 되돌리지 않는다. 대상은 확인한
     * 주최자명 변경 이력이다.
     */
    CONFIRM_ORGANIZER_NAME_CHANGE(AdminOperationTargetKind.ORGANIZER_NAME_CHANGE),

    /**
     * 정산 계좌 · 사업자 정보 변경 승인 — 요청한 새 값이 주최자에 적용된다(docs/11 "정산 계좌 변경", docs/01 "판매자 정보"). 대상은 승인한 변경
     * 요청이다.
     */
    APPROVE_ORGANIZER_CHANGE_REQUEST(AdminOperationTargetKind.ORGANIZER_CHANGE_REQUEST),

    /** 정산 계좌 · 사업자 정보 변경 반려 — 사유를 남긴다. 기존 값이 그대로다. 대상은 반려한 변경 요청이다. */
    REJECT_ORGANIZER_CHANGE_REQUEST(AdminOperationTargetKind.ORGANIZER_CHANGE_REQUEST),

    /** QR 재발행 — 열쇠를 바꾼다(docs/07 "QR 재발행"). 대상은 관객의 신청이다. */
    REISSUE_TICKET_QR(AdminOperationTargetKind.QR_REISSUE_REQUEST),

    /** QR 재발행 반려 — 사유를 남긴다. QR은 그대로다. 대상은 반려한 신청이다. */
    REJECT_QR_REISSUE(AdminOperationTargetKind.QR_REISSUE_REQUEST),

    /** 불가항력 인정 — 보류한 배상을 면제한다(docs/04 "불가항력이면 배상이 없습니다"). 대상은 주최자 취소 이력이다. */
    EXEMPT_COMPENSATION(AdminOperationTargetKind.ORGANIZER_CANCELLATION),

    /** 불가항력이 아니라고 보아 보류한 배상을 지급한다. 대상은 주최자 취소 이력이다. */
    PAY_COMPENSATION(AdminOperationTargetKind.ORGANIZER_CANCELLATION),

    /** 연기 · 장소 변경 승인 — 날짜와 장소가 바뀌고 이미 산 표에 공제 면제가 붙는다(docs/04). 대상은 승인한 신청이다. */
    APPROVE_EVENT_CHANGE(AdminOperationTargetKind.EVENT_CHANGE_REQUEST),

    /** 연기 · 장소 변경 반려 — 사유를 남긴다. 일정과 장소는 그대로다. 대상은 반려한 신청이다. */
    REJECT_EVENT_CHANGE(AdminOperationTargetKind.EVENT_CHANGE_REQUEST),

    /** 신고 닫기 — 신고자에게 결과 한 줄이 간다(docs/01 "신고"). 대상은 신고된 행사다. */
    CLOSE_EVENT_REPORTS(AdminOperationTargetKind.EVENT),

    /** 수정 요청 — 덜 고쳐져 다시 요청한 것도 같다(docs/01 "수정 요청"). 대상은 새 요청이다. */
    REQUEST_EVENT_CORRECTION(AdminOperationTargetKind.EVENT_CORRECTION_REQUEST),

    /** 수정 완료 확인. 대상은 확인한 요청이다. */
    CONFIRM_EVENT_CORRECTION(AdminOperationTargetKind.EVENT_CORRECTION_REQUEST),

    /** 행사 페이지 내리기(docs/01 "행사 페이지 내리기"). */
    TAKE_DOWN_EVENT_PAGE(AdminOperationTargetKind.EVENT),

    /** 행사 페이지 다시 올리기. */
    RESTORE_EVENT_PAGE(AdminOperationTargetKind.EVENT),

    /** 정산 완료 처리 — 대상은 행사다(docs/11 "정산 완료 처리는 관리자가 수동으로"). */
    COMPLETE_SETTLEMENT(AdminOperationTargetKind.EVENT),

    /** 미수금 납부 확인(docs/11 "정산액이 마이너스인 경우"). */
    CONFIRM_RECEIVABLE_PAYMENT(AdminOperationTargetKind.ORGANIZER_RECEIVABLE),

    /** 닫힌 주최자 다시 열기 승인 · 반려(docs/01 "닫힌 주최자를 다시 열 때"). */
    APPROVE_ORGANIZER_REOPENING(AdminOperationTargetKind.ORGANIZER_APPLICATION),
    REJECT_ORGANIZER_REOPENING(AdminOperationTargetKind.ORGANIZER_APPLICATION),

    /** 새 주최자 신청을 다시 열기 신청으로 돌림. */
    TURN_APPLICATION_INTO_REOPENING(AdminOperationTargetKind.ORGANIZER_APPLICATION),

    /** 공연 지연 대신 처리(docs/08 "공연 지연"). */
    HANDLE_PERFORMANCE_DELAY(AdminOperationTargetKind.EVENT),

    /** 출연자 변경 대신 알림(docs/04 "출연자 변경"). */
    ANNOUNCE_PERFORMER_CHANGE(AdminOperationTargetKind.EVENT),

    /** 주최자 정지 1~4단계(docs/01 "정지 4단계"). */
    SUSPEND_ORGANIZER(AdminOperationTargetKind.ORGANIZER),

    /** 주최자 정지 해제. */
    LIFT_ORGANIZER_SUSPENSION(AdminOperationTargetKind.ORGANIZER),

    /** 영구 정지로 차단한 사람 풀기. */
    LIFT_STAFF_BLOCK(AdminOperationTargetKind.STAFF_ACCOUNT),

    /** 관객 이용 정지(docs/01 "관객 이용 정지"). */
    SUSPEND_AUDIENCE(AdminOperationTargetKind.AUDIENCE_ACCOUNT),

    /** 관객 이용 정지 해제. */
    LIFT_AUDIENCE_SUSPENSION(AdminOperationTargetKind.AUDIENCE_ACCOUNT),

    /** 대신 취소 문의 등록(docs/08 "관리자 대신 취소"). */
    REGISTER_CANCELLATION_INQUIRY(AdminOperationTargetKind.BOOKING),

    /** 예매 대신 취소. */
    CANCEL_BOOKING_ON_BEHALF(AdminOperationTargetKind.BOOKING),

    /** 대신 취소 문의 반려. */
    REJECT_CANCELLATION_INQUIRY(AdminOperationTargetKind.BOOKING),

    /** 주최자 로고 초기화(docs/01 "공개 페이지"). */
    RESET_ORGANIZER_LOGO(AdminOperationTargetKind.ORGANIZER),

    /** 운영진 닉네임 초기화(docs/01 "수집 정보"). */
    RESET_STAFF_NICKNAME(AdminOperationTargetKind.STAFF_ACCOUNT),

    /** 운영진 소개 초기화. */
    RESET_STAFF_INTRODUCTION(AdminOperationTargetKind.STAFF_ACCOUNT),

    /** "기타" 장르를 정식 카테고리로 승격(docs/03 "카테고리"). */
    PROMOTE_EVENT_CATEGORY(AdminOperationTargetKind.EVENT_CATEGORY),

    /** 비사업자 주최자 정보 제공 요청 등록(docs/01 "판매자 정보"). */
    REGISTER_ORGANIZER_INFORMATION_REQUEST(AdminOperationTargetKind.ORGANIZER),

    /** 비사업자 주최자 정보 제공. */
    PROVIDE_ORGANIZER_INFORMATION(AdminOperationTargetKind.ORGANIZER),

    /** 비사업자 주최자 정보 제공 거절. */
    REJECT_ORGANIZER_INFORMATION_REQUEST(AdminOperationTargetKind.ORGANIZER),

    /** 마케팅 발송(docs/12 "마케팅 발송"). */
    SEND_MARKETING_MAIL(AdminOperationTargetKind.MARKETING_MAIL);

    private final AdminOperationTargetKind targetKind;

    AdminOperationKind(AdminOperationTargetKind targetKind) {
        this.targetKind = targetKind;
    }

    /** 이 조작의 대상 종류. */
    public AdminOperationTargetKind targetKind() {
        return targetKind;
    }
}
