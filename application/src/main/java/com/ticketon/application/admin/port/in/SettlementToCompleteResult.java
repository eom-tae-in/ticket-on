package com.ticketon.application.admin.port.in;

import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.domain.settlement.SettlementBalance;
import java.time.LocalDate;

/**
 * 정산을 기다리는 행사 한 줄.
 *
 * @param event           행사
 * @param dueDate         정산 기한
 * @param deadlineApproaching 기한이 다가왔거나 지났는지
 * @param balance         정산액. 이전 미수금까지 뺀 값이다
 */
public record SettlementToCompleteResult(ClosedEvent event, LocalDate dueDate, boolean deadlineApproaching, SettlementBalance balance) {
}
