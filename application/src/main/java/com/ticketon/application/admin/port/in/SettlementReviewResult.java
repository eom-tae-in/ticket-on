package com.ticketon.application.admin.port.in;

import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.domain.organizer.SettlementAccount;
import com.ticketon.domain.settlement.SettlementAmounts;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 정산 완료 확인 화면.
 *
 * @param event       행사
 * @param dueDate     정산 기한
 * @param amounts     정산 금액
 * @param account     받는 계좌, 번호 전체. 정산 계좌가 없는 주최자면 null
 * @param completedAt 정산을 마친 시각. 마치기 전이면 null
 */
public record SettlementReviewResult(ClosedEvent event, LocalDate dueDate, SettlementAmounts amounts, SettlementAccount account,
        Instant completedAt) {
}
