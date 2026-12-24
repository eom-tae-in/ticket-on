package com.ticketon.application.booking.port.in;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;

/**
 * 변경 확정 — 들어오는 포트. 새 자리의 결제창을 열 값을 준다. 승인과 실패는 새 예매와 같은 길({@link ApproveBookingPaymentUseCase},
 * {@link ReportPaymentFailureUseCase})이고, <b>승인되면 새 티켓을 발급하고 기존 티켓을 환불한다</b>. 승인될 때까지 기존 티켓은 그대로다.
 */
public interface RequestBookingChangeUseCase {

    /**
     * @throws NotFoundException      {@link GetBookingChangeUseCase}와 같다
     * @throws ConflictException      금액이 화면과 달라졌거나({@link BookingErrorCode#CHANGE_AMOUNT_CHANGED}), 바꿀 티켓이 그 사이 취소됐거나
     *                                ({@link BookingErrorCode#CHANGE_CHOICE_OUTDATED}), 앞의 결제 결과를 아직 모르면
     * @throws RuleViolationException 시간이 끝났거나, 확인이 빠졌거나, 그 사이 변경할 수 없게 됐으면
     */
    RequestBookingResult request(RequestBookingChangeCommand command);
}
