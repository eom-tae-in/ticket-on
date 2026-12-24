package com.ticketon.application.admin.query;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * 관리자 처리 목록의 아직 처리하지 않은 요청 하나 — 화면에 보일 칸만. 강조할지는 종류마다 기준이 달라 유스케이스가 정한다.
 *
 * @param kind       종류
 * @param targetId   대상 id — 종류마다 가리키는 표가 다르다(주최자 신청이면 신청서 id, 소유자 변경이면 소유자 변경 이력 id, 소유자 이전
 *                   신청이면 신청 id, 주최자명 변경이면 주최자명 변경 이력 id, 정산 계좌 · 사업자 정보 변경 확인이면 변경 요청 id). 누르면
 *                   그 대상의 처리 화면으로 간다.
 * @param title      제목 — 목록에서 읽는 한 줄(주최자 신청이면 신청한 이름 또는 단체명, 소유자 변경이면 "주최자명 · 넘긴 사람 → 받은 사람"
 *                   닉네임, 소유자 이전 신청이면 "주최자명 · 신청한 사람" 닉네임, 주최자명 변경이면 "바꾸기 전 이름 → 바꾼 이름", 정산 계좌 ·
 *                   사업자 정보 변경 확인이면 "주최자명 · 정산 계좌 변경"처럼 주최자명과 종류 — 값은 싣지 않는다)
 * @param receivedAt 접수 일시
 * @param relatedDates 기한을 정하는 날짜 — QR 재발행은 티켓의 관람일, 불가항력 확인은 행사가 끝난 날, 수정 요청은 주최자가 아직 고치지 않았을 때의 기한. 나머지는 비어 있다
 */
public record PendingAdminWork(AdminWorkKind kind, long targetId, String title, Instant receivedAt,
        List<LocalDate> relatedDates) {

    public PendingAdminWork {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(receivedAt, "receivedAt");
        relatedDates = List.copyOf(relatedDates);
    }

    /** 날짜와 상관없는 요청. */
    public PendingAdminWork(AdminWorkKind kind, long targetId, String title, Instant receivedAt) {
        this(kind, targetId, title, receivedAt, List.of());
    }
}
