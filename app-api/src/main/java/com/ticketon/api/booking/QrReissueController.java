package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.GetQrReissueFormUseCase;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.RequestQrReissueUseCase;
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

/** 산 관객의 QR 재발행 신청(docs/07 "QR 재발행"). 관객이 직접 재발행하는 길은 없다. */
@RestController
@RequestMapping("/api/audience/bookings/{bookingId}/qr-reissue")
@Tag(name = "QR 재발행 신청", description = "신청은 산 관객, 처리는 관리자 (docs/07 \"QR 재발행\")")
public class QrReissueController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final GetQrReissueFormUseCase getQrReissueFormUseCase;
    private final RequestQrReissueUseCase requestQrReissueUseCase;

    public QrReissueController(GetQrReissueFormUseCase getQrReissueFormUseCase, RequestQrReissueUseCase requestQrReissueUseCase) {
        this.getQrReissueFormUseCase = getQrReissueFormUseCase;
        this.requestQrReissueUseCase = requestQrReissueUseCase;
    }

    @Operation(summary = "신청 화면", description = "이 예매 건에서 QR이 있는 티켓. 내 예매 건이 아니면 404 BOOKING_NOT_FOUND.")
    @GetMapping
    public QrReissueFormResponse form(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId) {
        return QrReissueFormResponse.from(getQrReissueFormUseCase.get(new OwnBookingQuery(account, bookingId)));
    }

    @Operation(summary = "신청", description = "관리자 처리 목록에 올린다. QR은 관리자가 처리해야 바뀐다. 이미 신청한 티켓이면 409 QR_REISSUE_ALREADY_REQUESTED, "
            + "취소됐으면 409 TICKET_QR_CANCELLED, 공연이 끝났으면 409 TICKET_QR_ENDED, 이 예매 건의 티켓이 아니면 409 QR_REISSUE_CHOICE_OUTDATED.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void request(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId,
            @Valid @RequestBody RequestQrReissueRequest request) {
        requestQrReissueUseCase.request(request.toCommand(account, bookingId));
    }
}
