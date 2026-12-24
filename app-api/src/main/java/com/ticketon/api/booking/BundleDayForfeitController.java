package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.ForfeitBundleDayUseCase;
import com.ticketon.application.booking.port.in.GetBundleDayForfeitFormQuery;
import com.ticketon.application.booking.port.in.GetBundleDayForfeitFormUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 묶음권에서 출연자가 바뀐 날만 포기한다(docs/04 "묶음권은 바뀐 날만 포기합니다"). */
@RestController
@RequestMapping("/api/audience/tickets/{ticketId}/day-forfeit")
@Tag(name = "묶음권 하루 포기", description = "그날 몫 환불과 10% 배상 (docs/04)")
public class BundleDayForfeitController {

    private final GetBundleDayForfeitFormUseCase getBundleDayForfeitFormUseCase;
    private final ForfeitBundleDayUseCase forfeitBundleDayUseCase;

    public BundleDayForfeitController(GetBundleDayForfeitFormUseCase getBundleDayForfeitFormUseCase,
            ForfeitBundleDayUseCase forfeitBundleDayUseCase) {
        this.getBundleDayForfeitFormUseCase = getBundleDayForfeitFormUseCase;
        this.forfeitBundleDayUseCase = forfeitBundleDayUseCase;
    }

    @Operation(summary = "포기 화면", description = "지금 포기할 수 있는 날과 돌려받을 돈. 포기할 수 있는 날이 없으면 days가 비어 있다. 없는 티켓이면 404 "
            + "TICKET_NOT_FOUND, 남의 티켓이면 403 TICKET_NOT_OWNED.")
    @GetMapping
    public BundleDayForfeitFormResponse form(@CurrentAccount AccountRef account, @PathVariable long ticketId) {
        return BundleDayForfeitFormResponse.from(getBundleDayForfeitFormUseCase.get(new GetBundleDayForfeitFormQuery(account, ticketId)));
    }

    @Operation(summary = "하루 포기", description = "그날 몫을 환불하고 배상을 남긴다. 티켓과 나머지 날은 그대로다. 출연자가 바뀐 날이 아니면 409 FORFEIT_NOT_AVAILABLE, 그날 "
            + "입장했으면 409 FORFEIT_AFTER_ENTRY, 기한이 지났으면 409 FORFEIT_CLOSED, 이미 포기했으면 409 SESSION_ALREADY_FORFEITED.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forfeit(@CurrentAccount AccountRef account, @PathVariable long ticketId, @Valid @RequestBody ForfeitBundleDayRequest request) {
        forfeitBundleDayUseCase.forfeit(request.toCommand(account, ticketId));
    }
}
