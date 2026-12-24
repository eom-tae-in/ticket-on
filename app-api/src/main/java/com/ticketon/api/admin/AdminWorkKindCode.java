package com.ticketon.api.admin;

import com.ticketon.application.admin.query.AdminWorkKind;

/**
 * 관리자 처리 목록의 요청 종류의 API 이름 — 화면 타입에 쓰인다. 화면은 종류로 처리 화면을 고른다(주최자 신청 → 주최자 심사, 소유자 변경 →
 * 사후 확인, 소유자 이전 신청 → 소유자 이전 신청 심사, 주최자명 변경 → 사후 확인, 정산 계좌 · 사업자 정보 변경 확인 → 변경 확인).
 * <p>
 * 안쪽 값을 바깥에 그대로 내보내지 않으려고 따로 둔다. 이름은 안쪽 종류({@link AdminWorkKind})와 같다. 종류는 그 기능의 이슈가 더한다.
 */
public enum AdminWorkKindCode {

    /** 주최자 신청 — 대상 id는 신청서 id다. */
    ORGANIZER_APPLICATION(AdminWorkKind.ORGANIZER_APPLICATION),

    /** 소유자 변경(사후 확인) — 대상 id는 소유자 변경 이력 id다. 확인하면 목록에서 빠진다. */
    OWNERSHIP_CHANGE(AdminWorkKind.OWNERSHIP_CHANGE),

    /** 소유자 이전 신청 — 대상 id는 신청 id다. 심사 화면에서 승인 · 반려하면 목록에서 빠진다. */
    OWNERSHIP_CLAIM(AdminWorkKind.OWNERSHIP_CLAIM),

    /** 주최자명 변경(사후 확인) — 대상 id는 주최자명 변경 이력 id다. 확인하면 목록에서 빠진다. */
    ORGANIZER_NAME_CHANGE(AdminWorkKind.ORGANIZER_NAME_CHANGE),

    /** 정산 계좌 · 사업자 정보 변경 확인 — 대상 id는 변경 요청 id다. 확인 화면에서 승인 · 반려하면 목록에서 빠진다. */
    ORGANIZER_CHANGE_REQUEST(AdminWorkKind.ORGANIZER_CHANGE_REQUEST),

    /** QR 재발행 — 대상 id는 신청 id다. 처리 화면에서 재발행 · 반려하면 목록에서 빠진다. */
    QR_REISSUE(AdminWorkKind.QR_REISSUE),

    /** 예매 대신 취소 문의 — 대상 id는 문의 id다. 대신 취소 · 반려하면 목록에서 빠진다. */
    CANCELLATION_INQUIRY(AdminWorkKind.CANCELLATION_INQUIRY),

    /** 비사업자 주최자 정보 제공. */
    ORGANIZER_INFORMATION_REQUEST(AdminWorkKind.ORGANIZER_INFORMATION_REQUEST),

    /** 불가항력 확인 — 대상 id는 주최자 취소 이력 id다. 확인 화면에서 배상을 면제 · 지급하면 목록에서 빠진다. */
    FORCE_MAJEURE_REVIEW(AdminWorkKind.FORCE_MAJEURE_REVIEW),

    /** 연기 · 장소 변경 승인 — 대상 id는 신청 id다. 승인 화면에서 승인 · 반려하면 목록에서 빠진다. */
    EVENT_CHANGE_REQUEST(AdminWorkKind.EVENT_CHANGE_REQUEST),

    /** 신고 — 대상 id는 행사 id다. 행사에 조치하거나 결과를 정하면 목록에서 빠진다. */
    EVENT_REPORT(AdminWorkKind.EVENT_REPORT),

    /** 수정 요청 — 대상 id는 수정 요청 id다. 주최자가 [수정 완료]를 눌렀거나 기한이 지난 것이다. */
    EVENT_CORRECTION(AdminWorkKind.EVENT_CORRECTION),

    /** 미수금 납부 확인 — 대상 id는 미수금 id다. 납부를 확인하거나 다음 정산에서 빼면 목록에서 빠진다. */
    RECEIVABLE_PAYMENT(AdminWorkKind.RECEIVABLE_PAYMENT),

    /** 다시 열기 신청 — 대상 id는 신청서 id다. 주최자 심사 화면에서 승인 · 반려하면 목록에서 빠진다. */
    ORGANIZER_REOPENING(AdminWorkKind.ORGANIZER_REOPENING);

    private final AdminWorkKind kind;

    AdminWorkKindCode(AdminWorkKind kind) {
        this.kind = kind;
    }

    static AdminWorkKindCode from(AdminWorkKind kind) {
        for (AdminWorkKindCode code : values()) {
            if (code.kind == kind) {
                return code;
            }
        }
        throw new IllegalArgumentException("API 이름이 없는 처리 목록 종류: " + kind);
    }
}
