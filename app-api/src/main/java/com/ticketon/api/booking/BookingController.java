package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.GetBookingFormQuery;
import com.ticketon.application.booking.port.in.GetBookingFormUseCase;
import com.ticketon.application.booking.port.in.RequestBookingUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관객의 결제 화면과 결제 요청(docs/06 "결제"). 관객으로 로그인해야 열린다. */
@RestController
@RequestMapping("/api/audience/seat-holds/{holdId}")
@Tag(name = "예매 — 결제", description = "결제창을 열기 전에 예매 건을 먼저 만든다 (docs/06 \"결제\")")
public class BookingController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = "선점이 없거나 다른 관객의 것이면 404 SEAT_HOLD_NOT_FOUND, 시간이 끝났으면 409 SEAT_HOLD_EXPIRED, 다른 화면에서 새로 "
            + "골랐으면 409 SEAT_HOLD_REPLACED, 고른 것이 없으면 409 SEAT_HOLD_EMPTY, 정가로 진행할지 답하지 않았으면 409 REGULAR_PRICE_NOT_CONFIRMED. 쿠폰을 쓸 수 "
            + "없으면 409 COUPON_NOT_USABLE_FOR_EVENT · COUPON_USES_EXHAUSTED · COUPON_ALREADY_USED — 쿠폰 칸 아래에 보인다.";

    private final GetBookingFormUseCase getBookingFormUseCase;
    private final RequestBookingUseCase requestBookingUseCase;

    public BookingController(GetBookingFormUseCase getBookingFormUseCase, RequestBookingUseCase requestBookingUseCase) {
        this.getBookingFormUseCase = getBookingFormUseCase;
        this.requestBookingUseCase = requestBookingUseCase;
    }

    @Operation(summary = "결제 화면", description = "고른 자리와 가격, 예매자 정보, 받아야 하는 확인. 쿠폰 코드를 주면 그 쿠폰을 넣은 가격이다. " + REJECTIONS)
    @GetMapping("/payment-form")
    public BookingFormResponse getForm(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId,
            @Parameter(description = "쿠폰 코드", example = "SPRING20") @RequestParam(required = false) String couponCode) {
        return BookingFormResponse.from(getBookingFormUseCase.get(new GetBookingFormQuery(account, holdId, couponCode)));
    }

    @Operation(summary = "결제 요청", description = "결제 대기 예매 건을 만들고 결제 시간 7분을 연다. 돌려준 값으로 결제창을 연다. 다시 부르면 앞의 예매 건은 끝나고 새 예매번호가 나온다 — "
            + "7분은 새로 돌지 않는다. 확인이 빠졌으면 409 BOOKING_CONSENT_MISSING, 앞의 결제 결과를 아직 확인하고 있으면 409 PAYMENT_BEING_CONFIRMED. 그 사이 "
            + "판매가 멈췄거나 1인 총 매수를 넘게 됐으면 좌석을 고를 때와 같은 코드로 409. " + REJECTIONS)
    @PostMapping("/bookings")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentRequestResponse request(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId,
            @Valid @RequestBody RequestBookingRequest request) {
        return PaymentRequestResponse.from(requestBookingUseCase.request(request.toCommand(account, holdId)));
    }
}
