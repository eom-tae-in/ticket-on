package com.ticketon.application.admin.port.in;

import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.domain.settlement.OrganizerReceivable;
import com.ticketon.domain.settlement.SettlementAmounts;

/**
 * 미수금 납부 확인 화면.
 *
 * @param receivable 미수금
 * @param event      미수금이 생긴 행사
 * @param amounts    그 행사의 정산 금액
 */
public record ReceivableReviewResult(OrganizerReceivable receivable, ClosedEvent event, SettlementAmounts amounts) {
}
