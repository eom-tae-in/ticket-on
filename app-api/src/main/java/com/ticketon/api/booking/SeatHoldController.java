package com.ticketon.api.booking;

import com.ticketon.api.event.EventViewingPasses;
import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.CancelUnconfirmedTicketsCommand;
import com.ticketon.application.booking.port.in.CancelUnconfirmedTicketsUseCase;
import com.ticketon.application.booking.port.in.ChooseTicketQuantityCommand;
import com.ticketon.application.booking.port.in.ChooseTicketQuantityUseCase;
import com.ticketon.application.booking.port.in.ConfirmRegularPriceCommand;
import com.ticketon.application.booking.port.in.ConfirmRegularPriceUseCase;
import com.ticketon.application.booking.port.in.GetSeatHoldQuery;
import com.ticketon.application.booking.port.in.GetSeatHoldUseCase;
import com.ticketon.application.booking.port.in.GetSeatSelectionQuery;
import com.ticketon.application.booking.port.in.GetSeatSelectionUseCase;
import com.ticketon.application.booking.port.in.HoldSeatCommand;
import com.ticketon.application.booking.port.in.HoldSeatUseCase;
import com.ticketon.application.booking.port.in.ReleaseSeatCommand;
import com.ticketon.application.booking.port.in.ReleaseSeatUseCase;
import com.ticketon.application.booking.port.in.StartSeatHoldUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관객의 좌석 · 매수 선택(docs/06 "좌석 선점"). 관객으로 로그인해야 열린다. */
@RestController
@RequestMapping("/api/audience")
@Tag(name = "예매 — 좌석 · 매수 선택", description = "좌석을 누르는 즉시 잠근다. 선택 화면에 들어온 순간부터 10분 (docs/06 \"좌석 선점\")")
public class SeatHoldController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String HOLD_REJECTIONS = "없거나 다른 관객의 것이면 404 SEAT_HOLD_NOT_FOUND. 시간이 끝났으면 409 SEAT_HOLD_EXPIRED(\"시간이 "
            + "초과되어 좌석이 해제되었습니다\" — 좌석 선택부터 다시), 다른 화면에서 새로 골랐으면 409 SEAT_HOLD_REPLACED.";

    private static final String CHANGE_REJECTIONS = " 결제창을 열었으면 409 SEAT_HOLD_IN_PAYMENT. ";

    private static final String ELIGIBILITY_REJECTIONS = " 예매할 수 없는 관객 · 행사 · 회차면 409와 그 까닭(BOOKING_NOT_OPEN, SALES_PAUSED, BOOKING_CLOSED, "
            + "SESSION_BOOKING_CLOSED, SESSION_CANCELLED, AGE_RESTRICTED, AUDIENCE_SUSPENDED, TICKETS_PER_PERSON_EXCEEDED_ON_DATE 등). ";

    private final StartSeatHoldUseCase startSeatHoldUseCase;
    private final GetSeatHoldUseCase getSeatHoldUseCase;
    private final GetSeatSelectionUseCase getSeatSelectionUseCase;
    private final HoldSeatUseCase holdSeatUseCase;
    private final ReleaseSeatUseCase releaseSeatUseCase;
    private final ChooseTicketQuantityUseCase chooseTicketQuantityUseCase;
    private final ConfirmRegularPriceUseCase confirmRegularPriceUseCase;
    private final CancelUnconfirmedTicketsUseCase cancelUnconfirmedTicketsUseCase;

    public SeatHoldController(StartSeatHoldUseCase startSeatHoldUseCase, GetSeatHoldUseCase getSeatHoldUseCase,
            GetSeatSelectionUseCase getSeatSelectionUseCase, HoldSeatUseCase holdSeatUseCase, ReleaseSeatUseCase releaseSeatUseCase,
            ChooseTicketQuantityUseCase chooseTicketQuantityUseCase, ConfirmRegularPriceUseCase confirmRegularPriceUseCase,
            CancelUnconfirmedTicketsUseCase cancelUnconfirmedTicketsUseCase) {
        this.startSeatHoldUseCase = startSeatHoldUseCase;
        this.getSeatHoldUseCase = getSeatHoldUseCase;
        this.getSeatSelectionUseCase = getSeatSelectionUseCase;
        this.holdSeatUseCase = holdSeatUseCase;
        this.releaseSeatUseCase = releaseSeatUseCase;
        this.chooseTicketQuantityUseCase = chooseTicketQuantityUseCase;
        this.confirmRegularPriceUseCase = confirmRegularPriceUseCase;
        this.cancelUnconfirmedTicketsUseCase = cancelUnconfirmedTicketsUseCase;
    }

    @Operation(summary = "좌석(매수) 선택 시작", description = "선택 화면에 들어온 순간 부른다 — 10분이 돈다. 같은 회차로 다시 부르면 고른 좌석과 남은 시간이 이어지고, "
            + "다른 회차를 고르면 앞에서 고른 것이 풀린다. 없는 행사면 404 EVENT_NOT_FOUND, 암호를 맞히지 않은 암호 보호 행사면 403 EVENT_PASSWORD_NEEDED. "
            + "다른 회차의 결제창을 열어 두었으면 409 SEAT_HOLD_IN_PAYMENT."
            + ELIGIBILITY_REJECTIONS)
    @PostMapping("/events/{publicAddress}/seat-holds")
    public SeatHoldResponse start(@CurrentAccount AccountRef account, @PathVariable String publicAddress,
            @Valid @RequestBody StartSeatHoldRequest body, HttpServletRequest request) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        EventPublicAddress address = new EventPublicAddress(publicAddress);
        return SeatHoldResponse.from(startSeatHoldUseCase.start(body.toCommand(account, address, EventViewingPasses.find(request, address))));
    }

    @Operation(summary = "고른 좌석 · 매수와 남은 시간", description = HOLD_REJECTIONS)
    @GetMapping("/seat-holds/{holdId}")
    public SeatHoldResponse get(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId) {
        return SeatHoldResponse.from(getSeatHoldUseCase.get(new GetSeatHoldQuery(account, holdId)));
    }

    @Operation(summary = "선택 화면", description = "구역 색 · 가격과 좌석의 자리 · 상태. 좌석 번호는 넣지 않는다. 다른 관객이 고른 좌석을 반영하려면 되풀이해 부른다. "
            + HOLD_REJECTIONS)
    @GetMapping("/seat-holds/{holdId}/seat-selection")
    public SeatSelectionResponse getSeatSelection(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId) {
        return SeatSelectionResponse.from(getSeatSelectionUseCase.get(new GetSeatSelectionQuery(account, holdId)));
    }

    @Operation(summary = "좌석 고르기", description = "누르는 즉시 잠근다. 다른 관객이 먼저 골랐으면 409 SEAT_ALREADY_TAKEN(\"방금 다른 분이 선택했습니다\"), 팔지 않는 "
            + "좌석이면 409 SEAT_NOT_FOR_SALE — 둘 다 그 좌석을 바로 UNAVAILABLE(회색)로 바꾼다. 1회 선택 매수를 넘으면 409 SEATS_PER_SELECTION_EXCEEDED. "
            + "이미 내가 고른 좌석이면 그대로 둔다." + ELIGIBILITY_REJECTIONS + HOLD_REJECTIONS + CHANGE_REJECTIONS)
    @PutMapping("/seat-holds/{holdId}/seats/{seatId}")
    public SeatHoldResponse holdSeat(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long seatId) {
        return SeatHoldResponse.from(holdSeatUseCase.hold(new HoldSeatCommand(account, holdId, seatId)));
    }

    @Operation(summary = "좌석 놓기", description = "다시 누르면 풀린다. 고르지 않은 좌석이면 그대로 둔다. " + HOLD_REJECTIONS + CHANGE_REJECTIONS)
    @DeleteMapping("/seat-holds/{holdId}/seats/{seatId}")
    public SeatHoldResponse releaseSeat(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long seatId) {
        return SeatHoldResponse.from(releaseSeatUseCase.release(new ReleaseSeatCommand(account, holdId, seatId)));
    }

    @Operation(summary = "수량형 매수 정하기", description = "묶음권이면 장수다 — 고른 회차마다 그만큼 잡는다. 남은 자리가 모자라면 409 REMAINING_NOT_ENOUGH, 1회 선택 매수를 "
            + "넘으면 409 SEATS_PER_SELECTION_EXCEEDED, 지정석을 고른 채면 409 SEATS_AND_QUANTITY_NOT_MIXED." + ELIGIBILITY_REJECTIONS
            + HOLD_REJECTIONS + CHANGE_REJECTIONS)
    @PutMapping("/seat-holds/{holdId}/quantity")
    public SeatHoldResponse chooseQuantity(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId, @Valid @RequestBody ChooseTicketQuantityRequest request) {
        return SeatHoldResponse.from(chooseTicketQuantityUseCase.choose(
                new ChooseTicketQuantityCommand(account, holdId, request.zoneId(), request.count())));
    }

    @Operation(summary = "정가로 진행 — [계속]", description = "\"조기예매가 방금 마감되었습니다. 정가로 진행하시겠습니까?\"에 [계속]을 눌렀다. 묻고 있지 않으면 그대로 "
            + "둔다. 같은 가격의 다음 좌석은 다시 묻지 않는다. " + HOLD_REJECTIONS + CHANGE_REJECTIONS)
    @PostMapping("/seat-holds/{holdId}/regular-price/confirm")
    public SeatHoldResponse confirmRegularPrice(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId) {
        return SeatHoldResponse.from(confirmRegularPriceUseCase.confirm(new ConfirmRegularPriceCommand(account, holdId)));
    }

    @Operation(summary = "정가로 진행하지 않기 — [좌석 취소]", description = "묻고 있던 티켓만 놓는다. 조기예매를 받은 티켓은 남는다. 묻고 있지 않으면 그대로 둔다. "
            + HOLD_REJECTIONS + CHANGE_REJECTIONS)
    @PostMapping("/seat-holds/{holdId}/regular-price/cancel")
    public SeatHoldResponse cancelUnconfirmedTickets(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long holdId) {
        return SeatHoldResponse.from(cancelUnconfirmedTicketsUseCase.cancel(new CancelUnconfirmedTicketsCommand(account, holdId)));
    }
}
