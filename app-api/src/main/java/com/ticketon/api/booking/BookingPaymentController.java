package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.ApproveBookingPaymentUseCase;
import com.ticketon.application.booking.port.in.ReportPaymentFailureUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 결제창에서 돌아온 뒤의 승인과 실패(docs/06 "실패·중단·이탈을 구분합니다"). 관객으로 로그인해야 열린다. */
@RestController
@RequestMapping("/api/audience/bookings")
@Tag(name = "예매 — 결제", description = "결제창을 열기 전에 예매 건을 먼저 만든다 (docs/06 \"결제\")")
public class BookingPaymentController {

    private static final String NOT_FOUND = " 없거나 다른 관객의 예매 건이면 404 BOOKING_NOT_FOUND.";

    private final ApproveBookingPaymentUseCase approveBookingPaymentUseCase;
    private final ReportPaymentFailureUseCase reportPaymentFailureUseCase;

    public BookingPaymentController(ApproveBookingPaymentUseCase approveBookingPaymentUseCase,
            ReportPaymentFailureUseCase reportPaymentFailureUseCase) {
        this.approveBookingPaymentUseCase = approveBookingPaymentUseCase;
        this.reportPaymentFailureUseCase = reportPaymentFailureUseCase;
    }

    @Operation(summary = "결제 승인", description = "결제창이 성공 주소로 돌려보내면 부른다. 결과는 status로 가른다 — PAID면 티켓이 나왔고, FAILED면 failureMessage를 "
            + "보이고, NEEDS_CONFIRMATION이면 다시 결제하지 말라고 알린다. 다시 불러도 두 번 결제되지 않는다. 금액이 예매 건과 다르면 409 PAYMENT_AMOUNT_MISMATCH."
            + NOT_FOUND)
    @PostMapping("/payment-approval")
    public BookingPaymentResponse approve(@CurrentAccount AccountRef account, @Valid @RequestBody ApproveBookingPaymentRequest request) {
        return BookingPaymentResponse.from(approveBookingPaymentUseCase.approve(request.toCommand(account)));
    }

    @Operation(summary = "결제창 실패", description = "결제창이 실패 주소로 돌려보내면 부른다. 자리는 지키고 남은 시간을 되살린다. 관객이 창을 닫은 코드면 아무것도 바꾸지 않고 "
            + "AWAITING_PAYMENT를 돌려준다." + NOT_FOUND)
    @PostMapping("/payment-failure")
    public BookingPaymentResponse reportFailure(@CurrentAccount AccountRef account, @Valid @RequestBody ReportPaymentFailureRequest request) {
        return BookingPaymentResponse.from(reportPaymentFailureUseCase.report(request.toCommand(account)));
    }
}
