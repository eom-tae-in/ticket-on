package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.GetQrReissueRequestQuery;
import com.ticketon.application.admin.port.in.GetQrReissueRequestUseCase;
import com.ticketon.application.admin.port.in.ReissueTicketQrUseCase;
import com.ticketon.application.admin.port.in.RejectQrReissueUseCase;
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

/** QR 재발행 처리 — 관리자 영역(/api/admin)이라 관리자로 로그인해야 열린다. 재발행과 반려는 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/qr-reissue-requests/{requestId}")
@Tag(name = "QR 재발행 처리", description = "처리 목록의 'QR 재발행' (docs/07 \"QR 재발행 — 처리\")")
public class QrReissueReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final GetQrReissueRequestUseCase getQrReissueRequestUseCase;
    private final ReissueTicketQrUseCase reissueTicketQrUseCase;
    private final RejectQrReissueUseCase rejectQrReissueUseCase;

    public QrReissueReviewController(GetQrReissueRequestUseCase getQrReissueRequestUseCase, ReissueTicketQrUseCase reissueTicketQrUseCase,
            RejectQrReissueUseCase rejectQrReissueUseCase) {
        this.getQrReissueRequestUseCase = getQrReissueRequestUseCase;
        this.reissueTicketQrUseCase = reissueTicketQrUseCase;
        this.rejectQrReissueUseCase = rejectQrReissueUseCase;
    }

    @Operation(summary = "처리 화면", description = "처리 목록의 QR_REISSUE 항목(대상 id). 이미 처리한 신청도 결과와 함께 본다. 없는 신청이면 404 "
            + "QR_REISSUE_REQUEST_NOT_FOUND.")
    @GetMapping
    public QrReissueRequestResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId) {
        return QrReissueRequestResponse.from(getQrReissueRequestUseCase.get(new GetQrReissueRequestQuery(account, requestId)));
    }

    @Operation(summary = "재발행", description = "고른 티켓의 QR을 새로 발급한다. 지금 QR과 공유 링크는 바로 무효가 되고 관객에게 메일과 문자가 간다. 이미 처리했으면 409 "
            + "QR_REISSUE_ALREADY_REVIEWED, 그 사이 취소된 티켓이면 409 TICKET_ALREADY_CANCELLED.")
    @PostMapping("/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reissue(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId,
            @Valid @RequestBody ReissueTicketQrRequest request) {
        reissueTicketQrUseCase.reissue(request.toCommand(account, requestId));
    }

    @Operation(summary = "반려", description = "QR은 그대로 두고 사유를 관객에게 메일로 알린다. 이미 처리했으면 409 QR_REISSUE_ALREADY_REVIEWED.")
    @PostMapping("/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId,
            @Valid @RequestBody RejectQrReissueRequest request) {
        rejectQrReissueUseCase.reject(request.toCommand(account, requestId));
    }
}
