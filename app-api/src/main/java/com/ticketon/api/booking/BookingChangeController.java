package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.GetBookingChangeFormUseCase;
import com.ticketon.application.booking.port.in.GetBookingChangeUseCase;
import com.ticketon.application.booking.port.in.GetSeatHoldQuery;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.RequestBookingChangeUseCase;
import com.ticketon.application.booking.port.in.StartBookingChangeUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 관객이 직접 하는 예매 변경(docs/08 "예매 변경"). 새 자리를 먼저 결제하고, 승인되면 기존 티켓을 환불한다. */
@RestController
@RequestMapping("/api/audience")
@Tag(name = "예매 변경", description = "새 자리를 결제한 뒤에 기존 티켓을 환불한다 (docs/08 \"예매 변경\")")
public class BookingChangeController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REFUSALS = "관람일이 지났거나 예매가 끝났으면 409 CHANGE_CLOSED, 판매가 멈췄으면 409 CHANGE_SALES_PAUSED, 묶음권이면 409 "
            + "BUNDLE_NOT_CHANGEABLE, 그 사이 취소됐거나 바뀐 티켓이면 409 CHANGE_CHOICE_OUTDATED. ";

    private final GetBookingChangeFormUseCase getBookingChangeFormUseCase;
    private final StartBookingChangeUseCase startBookingChangeUseCase;
    private final GetBookingChangeUseCase getBookingChangeUseCase;
    private final RequestBookingChangeUseCase requestBookingChangeUseCase;

    public BookingChangeController(GetBookingChangeFormUseCase getBookingChangeFormUseCase, StartBookingChangeUseCase startBookingChangeUseCase,
            GetBookingChangeUseCase getBookingChangeUseCase, RequestBookingChangeUseCase requestBookingChangeUseCase) {
        this.getBookingChangeFormUseCase = getBookingChangeFormUseCase;
        this.startBookingChangeUseCase = startBookingChangeUseCase;
        this.getBookingChangeUseCase = getBookingChangeUseCase;
        this.requestBookingChangeUseCase = requestBookingChangeUseCase;
    }

    @Operation(summary = "변경할 티켓과 회차", description = "이 예매 건의 취소되지 않은 티켓과 옮길 수 있는 회차. 바꿀 수 없는 티켓은 까닭을 함께 준다. 내 예매 건이 아니면 404 "
            + "BOOKING_NOT_FOUND.")
    @GetMapping("/bookings/{bookingId}/change")
    public BookingChangeFormResponse form(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId) {
        return BookingChangeFormResponse.from(getBookingChangeFormUseCase.get(new OwnBookingQuery(account, bookingId)));
    }

    @Operation(summary = "변경할 자리 고르기 시작", description = "기존 티켓은 그대로 두고 새 자리를 잡을 선점을 연다. 자리는 새 예매와 같은 주소로 고르고, 바꿀 장수만큼 골라야 한다. "
            + REFUSALS + "그 밖의 거절은 새 예매의 선점과 같다.")
    @PostMapping("/bookings/{bookingId}/change")
    public SeatHoldResponse start(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId,
            @Valid @RequestBody StartBookingChangeRequest request) {
        return SeatHoldResponse.from(startBookingChangeUseCase.start(request.toCommand(account, bookingId)));
    }

    @Operation(summary = "변경 확정 화면", description = "기존 티켓의 환불과 새 자리의 결제, 그 차이. 고른 장수가 다르면 409 CHANGE_TICKET_COUNT_DIFFERS, 변경하려고 잡은 "
            + "선점이 아니면 404 SEAT_HOLD_NOT_FOUND, 시간이 끝났으면 409 SEAT_HOLD_EXPIRED. " + REFUSALS)
    @GetMapping("/seat-holds/{holdId}/change")
    public BookingChangeResponse get(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId) {
        return BookingChangeResponse.from(getBookingChangeUseCase.get(new GetSeatHoldQuery(account, holdId)));
    }

    @Operation(summary = "변경 확정", description = "새 자리의 결제창을 열 값을 준다. 결제 승인과 실패는 새 예매와 같은 주소로 알리고, 승인되면 새 티켓이 나오고 기존 티켓이 환불된다. "
            + "승인되지 않으면 기존 티켓은 그대로다. 금액이 화면과 달라졌으면 409 CHANGE_AMOUNT_CHANGED — 화면을 다시 읽는다. 확인이 빠졌으면 409 "
            + "BOOKING_CONSENT_MISSING. " + REFUSALS)
    @PostMapping("/seat-holds/{holdId}/change")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentRequestResponse request(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId,
            @Valid @RequestBody RequestBookingChangeRequest request) {
        return PaymentRequestResponse.from(requestBookingChangeUseCase.request(request.toCommand(account, holdId)));
    }
}
