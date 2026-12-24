package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.CancelTicketsUseCase;
import com.ticketon.application.booking.port.in.GetCancellationFormQuery;
import com.ticketon.application.booking.port.in.GetCancellationFormUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관객이 직접 하는 예매 취소(docs/08 "관객이 직접, 자동 환불"). 판매가 중단된 행사도, 이용 정지된 계정도 막지 않는다. */
@RestController
@RequestMapping("/api/audience/events/{publicAddress}/cancellation")
@Tag(name = "예매 취소", description = "환불액을 먼저 보고 바로 취소한다 (docs/08)")
public class TicketCancellationController {

    private final GetCancellationFormUseCase getCancellationFormUseCase;
    private final CancelTicketsUseCase cancelTicketsUseCase;

    public TicketCancellationController(GetCancellationFormUseCase getCancellationFormUseCase, CancelTicketsUseCase cancelTicketsUseCase) {
        this.getCancellationFormUseCase = getCancellationFormUseCase;
        this.cancelTicketsUseCase = cancelTicketsUseCase;
    }

    @Operation(summary = "취소 화면", description = "이 행사에서 산, 취소되지 않은 티켓과 지금 취소할 때의 환불. 여러 예매 건이면 함께 고를 수 있고 환불은 건별로 나간다. "
            + "취소되지 않은 티켓이 없으면 404 BOOKING_NOT_FOUND.")
    @GetMapping
    public CancellationFormResponse form(@CurrentAccount AccountRef account, @PathVariable String publicAddress) {
        return CancellationFormResponse.from(getCancellationFormUseCase.get(new GetCancellationFormQuery(account, addressOf(publicAddress))));
    }

    @Operation(summary = "예매 취소", description = "고른 티켓을 모두 취소하고 자동으로 환불한다. 하나라도 막히면 아무것도 취소하지 않는다. "
            + "취소 기한이 지났으면 409 CANCELLATION_CLOSED, 입장했으면 409 CANCELLATION_AFTER_ENTRY. "
            + "그사이 티켓이 바뀌었으면 409 CANCELLATION_CHOICE_OUTDATED, 환불액이 화면과 달라졌으면 409 CANCELLATION_REFUND_CHANGED — 화면을 다시 읽는다.")
    @PostMapping
    public CancelTicketsResponse cancel(@CurrentAccount AccountRef account, @PathVariable String publicAddress,
            @Valid @RequestBody CancelTicketsRequest body) {
        return CancelTicketsResponse.from(cancelTicketsUseCase.cancel(body.toCommand(account, addressOf(publicAddress))));
    }

    private static EventPublicAddress addressOf(String publicAddress) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        return new EventPublicAddress(publicAddress);
    }
}
