package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.CompleteSettlementUseCase;
import com.ticketon.application.admin.port.in.GetSettlementsUseCase;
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

/** 관리자 — 정산 완료 처리. */
@RestController
@RequestMapping("/api/admin/settlements")
@Tag(name = "정산 완료 처리", description = "끝난 행사의 정산을 관리자가 손으로 마친다 (docs/11 \"정산\")")
public class SettlementReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final GetSettlementsUseCase getSettlementsUseCase;
    private final CompleteSettlementUseCase completeSettlementUseCase;

    public SettlementReviewController(GetSettlementsUseCase getSettlementsUseCase, CompleteSettlementUseCase completeSettlementUseCase) {
        this.getSettlementsUseCase = getSettlementsUseCase;
        this.completeSettlementUseCase = completeSettlementUseCase;
    }

    @Operation(summary = "정산 대기 목록", description = "끝났거나 모두 취소됐는데 정산을 마치지 않은 행사 전부.")
    @GetMapping
    public SettlementListResponse list(@CurrentAccount AccountRef account) {
        return SettlementListResponse.from(getSettlementsUseCase.list(account));
    }

    @Operation(summary = "확인 화면", description = "받는 계좌의 번호를 모두 보여 준다. 마친 정산도 그때의 금액과 계좌로 본다. 없거나 아직 끝나지 않은 행사면 404 "
            + "EVENT_NOT_FOUND.")
    @GetMapping("/{eventId}")
    public SettlementReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return SettlementReviewResponse.from(getSettlementsUseCase.get(account, eventId));
    }

    @Operation(summary = "정산 완료", description = "행사가 '정산 완료'가 되고 운영진에게 메일이 간다. 마이너스면 미수금이 생긴다. 이미 마쳤으면 409 "
            + "SETTLEMENT_ALREADY_COMPLETED, 끝나지 않은 행사면 409 SETTLEMENT_NOT_AVAILABLE, 불가항력 확인이 남았으면 409 COMPENSATION_UNDECIDED, "
            + "본 뒤에 금액이나 계좌가 바뀌었으면 409 SETTLEMENT_CHANGED, 정산 계좌가 없으면 409 SETTLEMENT_ACCOUNT_MISSING, 영구 정지된 주최자면 409 SETTLEMENT_HELD.")
    @PostMapping("/{eventId}/completion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void complete(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @RequestBody @Valid CompleteSettlementRequest request) {
        completeSettlementUseCase.complete(request.toCommand(account, eventId));
    }
}
