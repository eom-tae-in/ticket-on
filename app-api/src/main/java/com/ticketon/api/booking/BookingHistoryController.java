package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.GetBookingHistoryQuery;
import com.ticketon.application.booking.port.in.GetBookingHistoryUseCase;
import com.ticketon.application.booking.port.in.GetBookingSummaryUseCase;
import com.ticketon.application.booking.port.in.GetPaymentHistoryUseCase;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 산 뒤에 보는 예매 내역(docs/13 "예매 내역"). 관객으로 로그인해야 열린다. */
@RestController
@RequestMapping("/api/audience/bookings")
@Tag(name = "예매 내역", description = "행사로 묶고 예매 건으로 나눈다 (docs/07, docs/08)")
public class BookingHistoryController {

    private static final String NOT_FOUND = " 없거나 다른 관객의 것이거나 결제를 마치지 않은 예매 건이면 404 BOOKING_NOT_FOUND.";

    private final GetBookingHistoryUseCase getBookingHistoryUseCase;
    private final GetBookingSummaryUseCase getBookingSummaryUseCase;
    private final GetPaymentHistoryUseCase getPaymentHistoryUseCase;

    public BookingHistoryController(GetBookingHistoryUseCase getBookingHistoryUseCase, GetBookingSummaryUseCase getBookingSummaryUseCase,
            GetPaymentHistoryUseCase getPaymentHistoryUseCase) {
        this.getBookingHistoryUseCase = getBookingHistoryUseCase;
        this.getBookingSummaryUseCase = getBookingSummaryUseCase;
        this.getPaymentHistoryUseCase = getPaymentHistoryUseCase;
    }

    @Operation(summary = "내 예매 내역", description = "행사마다 카드 하나. 다가오는 예매와 지난 예매로 나누고 최근에 예매한 차례로 늘어놓는다. 취소된 티켓도 까닭과 함께 남는다. "
            + "초대권과 공유받은 표는 나오지 않는다.")
    @GetMapping
    public BookingHistoryResponse history(@CurrentAccount AccountRef account) {
        return BookingHistoryResponse.from(getBookingHistoryUseCase.get(new GetBookingHistoryQuery(account)));
    }

    @Operation(summary = "예매 완료 화면", description = "방금 마친 예매 건의 요약." + NOT_FOUND)
    @GetMapping("/{bookingId}")
    public BookingSummaryResponse summary(@CurrentAccount AccountRef account, @PathVariable long bookingId) {
        return BookingSummaryResponse.from(getBookingSummaryUseCase.get(new OwnBookingQuery(account, bookingId)));
    }

    @Operation(summary = "결제 · 환불 내역", description = "돈이 움직일 때마다 한 줄, 오래된 것부터." + NOT_FOUND)
    @GetMapping("/{bookingId}/payment-history")
    public PaymentHistoryResponse paymentHistory(@CurrentAccount AccountRef account, @PathVariable long bookingId) {
        return PaymentHistoryResponse.from(getPaymentHistoryUseCase.get(new OwnBookingQuery(account, bookingId)));
    }
}
