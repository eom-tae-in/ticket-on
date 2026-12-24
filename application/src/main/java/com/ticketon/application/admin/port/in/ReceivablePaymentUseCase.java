package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import java.time.LocalDate;

/** 미수금 납부 확인 — 관리자 처리 목록의 항목(docs/11 "정산액이 마이너스인 경우"). */
public interface ReceivablePaymentUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없는 미수금이면 */
    ReceivableReviewResult get(AccountRef admin, long receivableId);

    /**
     * 납부를 확인해 미수금을 닫는다.
     *
     * @param paidOn 입금일
     * @throws com.ticketon.domain.error.NotFoundException      없는 미수금이면
     * @throws com.ticketon.domain.error.RuleViolationException 이미 닫혔거나 입금일이 범위 밖이면
     */
    void confirm(AccountRef admin, long receivableId, LocalDate paidOn);
}
