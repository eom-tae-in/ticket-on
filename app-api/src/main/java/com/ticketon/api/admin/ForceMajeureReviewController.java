package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.DecideForceMajeureCommand;
import com.ticketon.application.admin.port.in.DecideForceMajeureUseCase;
import com.ticketon.application.admin.port.in.GetForceMajeureReviewQuery;
import com.ticketon.application.admin.port.in.GetForceMajeureReviewUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 불가항력 확인 — 관리자 영역(/api/admin)이라 관리자로 로그인해야 열린다. 면제와 지급은 조작 기록에 남고 되돌릴 수 없다. */
@RestController
@RequestMapping("/api/admin/force-majeure-reviews/{cancellationId}")
@Tag(name = "불가항력 확인", description = "처리 목록의 '불가항력 확인' (docs/04 \"불가항력이면 배상이 없습니다\")")
public class ForceMajeureReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = " 결과는 예매자와 주최자에게 메일로 간다. 없는 취소면 404 CANCELLATION_NOT_FOUND, 이미 정했으면 409 "
            + "COMPENSATION_ALREADY_DECIDED.";

    private final GetForceMajeureReviewUseCase getForceMajeureReviewUseCase;
    private final DecideForceMajeureUseCase decideForceMajeureUseCase;

    public ForceMajeureReviewController(GetForceMajeureReviewUseCase getForceMajeureReviewUseCase,
            DecideForceMajeureUseCase decideForceMajeureUseCase) {
        this.getForceMajeureReviewUseCase = getForceMajeureReviewUseCase;
        this.decideForceMajeureUseCase = decideForceMajeureUseCase;
    }

    @Operation(summary = "확인 화면", description = "처리 목록의 FORCE_MAJEURE_REVIEW 항목(대상 id). 이미 정한 것도 결과와 함께 본다. 없거나 배상을 보류하지 않은 "
            + "취소면 404 CANCELLATION_NOT_FOUND.")
    @GetMapping
    public ForceMajeureReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long cancellationId) {
        return ForceMajeureReviewResponse.from(getForceMajeureReviewUseCase.get(new GetForceMajeureReviewQuery(account, cancellationId)));
    }

    @Operation(summary = "배상 면제", description = "불가항력으로 인정한다." + REJECTIONS)
    @PostMapping("/exemption")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void exempt(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long cancellationId) {
        decideForceMajeureUseCase.decide(new DecideForceMajeureCommand(account, cancellationId, true));
    }

    @Operation(summary = "배상 지급", description = "불가항력이 아니라고 본다. 예매 건마다 결제 · 환불 내역에 배상 한 줄이 남는다." + REJECTIONS)
    @PostMapping("/payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void pay(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long cancellationId) {
        decideForceMajeureUseCase.decide(new DecideForceMajeureCommand(account, cancellationId, false));
    }
}
