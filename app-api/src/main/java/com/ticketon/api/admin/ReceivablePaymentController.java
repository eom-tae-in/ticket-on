package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ReceivablePaymentUseCase;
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

/** 관리자 — 미수금 납부 확인. */
@RestController
@RequestMapping("/api/admin/receivables/{receivableId}")
@Tag(name = "미수금 납부 확인", description = "처리 목록의 '미수금 납부 확인' (docs/11 \"정산액이 마이너스인 경우\")")
public class ReceivablePaymentController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final ReceivablePaymentUseCase receivablePaymentUseCase;

    public ReceivablePaymentController(ReceivablePaymentUseCase receivablePaymentUseCase) {
        this.receivablePaymentUseCase = receivablePaymentUseCase;
    }

    @Operation(summary = "확인 화면", description = "처리 목록의 RECEIVABLE_PAYMENT 항목(대상 id). 닫힌 미수금도 본다. 없으면 404 RECEIVABLE_NOT_FOUND.")
    @GetMapping
    public ReceivableReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long receivableId) {
        return ReceivableReviewResponse.from(receivablePaymentUseCase.get(account, receivableId));
    }

    @Operation(summary = "납부 확인", description = "미수금을 닫는다. 이미 닫혔으면 409 RECEIVABLE_ALREADY_CLOSED, 입금일이 범위 밖이면 409 "
            + "RECEIVABLE_PAID_ON_OUT_OF_RANGE, 없으면 404 RECEIVABLE_NOT_FOUND.")
    @PostMapping("/payment-confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long receivableId,
            @RequestBody @Valid ConfirmReceivablePaymentRequest request) {
        receivablePaymentUseCase.confirm(account, receivableId, request.paidOn());
    }
}
