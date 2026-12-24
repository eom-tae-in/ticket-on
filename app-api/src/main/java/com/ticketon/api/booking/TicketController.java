package com.ticketon.api.booking;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.booking.port.in.GetSharedTicketUseCase;
import com.ticketon.application.booking.port.in.GetTicketQrQuery;
import com.ticketon.application.booking.port.in.GetTicketQrUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 티켓의 QR — 산 사람은 로그인해서, 받은 사람은 공유 링크로 연다(docs/07). */
@RestController
@Tag(name = "티켓", description = "QR 보기와 공유 링크 (docs/07 \"일행에게 티켓 전달\")")
public class TicketController {

    private final GetTicketQrUseCase getTicketQrUseCase;
    private final GetSharedTicketUseCase getSharedTicketUseCase;

    public TicketController(GetTicketQrUseCase getTicketQrUseCase, GetSharedTicketUseCase getSharedTicketUseCase) {
        this.getTicketQrUseCase = getTicketQrUseCase;
        this.getSharedTicketUseCase = getSharedTicketUseCase;
    }

    @Operation(summary = "QR 보기", description = "산 사람만 연다. 같은 예매 건의 다른 유효한 티켓을 함께 주어 차례로 넘겨 볼 수 있다. 없으면 404 TICKET_NOT_FOUND, 남의 "
            + "티켓이면 403 TICKET_NOT_OWNED, 취소됐으면 409 TICKET_QR_CANCELLED, 회차가 모두 끝났으면 409 TICKET_QR_ENDED.")
    @GetMapping("/api/audience/tickets/{ticketId}")
    public TicketQrResponse qr(@CurrentAccount AccountRef account, @PathVariable long ticketId) {
        return TicketQrResponse.from(getTicketQrUseCase.get(new GetTicketQrQuery(account, ticketId)));
    }

    @Operation(summary = "공유 링크 열기", description = "로그인이 필요 없다. 무효가 된 링크면 200에 까닭(invalid)을 담는다. 아무 티켓도 가리키지 않으면 404 "
            + "TICKET_NOT_FOUND.")
    @GetMapping("/api/public/shared-tickets/{qrKey}")
    public SharedTicketResponse shared(@PathVariable String qrKey) {
        return SharedTicketResponse.from(getSharedTicketUseCase.get(qrKey));
    }
}
