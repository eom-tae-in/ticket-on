package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.HandleEventCorrectionUseCase;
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

/** 수정 완료 확인 — 처리 목록의 수정 요청(EVENT_CORRECTION)이다. 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/event-corrections/{correctionId}")
@Tag(name = "수정 완료 확인", description = "주최자가 고친 것을 확인하고 끝내거나 다시 요청한다 (docs/01 \"수정 요청\")")
public class EventCorrectionReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final HandleEventCorrectionUseCase handleEventCorrectionUseCase;

    public EventCorrectionReviewController(HandleEventCorrectionUseCase handleEventCorrectionUseCase) {
        this.handleEventCorrectionUseCase = handleEventCorrectionUseCase;
    }

    @Operation(summary = "확인 화면", description = "요청 내용과 고친 곳의 앞뒤. 없는 요청이면 404 CORRECTION_NOT_FOUND.")
    @GetMapping
    public EventCorrectionReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long correctionId) {
        return EventCorrectionReviewResponse.from(handleEventCorrectionUseCase.get(account, correctionId));
    }

    @Operation(summary = "확인 완료", description = "이미 끝난 요청이면 409 CORRECTION_ALREADY_CLOSED.")
    @PostMapping("/confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirm(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long correctionId) {
        handleEventCorrectionUseCase.confirm(account, correctionId);
    }

    @Operation(summary = "다시 요청", description = "이 요청을 끝내고 같은 곳에 새 요청을 보낸다. 기한은 오늘부터 3일이다. 이미 끝난 요청이면 409 CORRECTION_ALREADY_CLOSED, 그 "
            + "사이 판매가 끝났으면 409 CORRECTION_NOT_POSSIBLE.")
    @PostMapping("/request-again")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void requestAgain(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long correctionId,
            @Valid @RequestBody RequestCorrectionAgainRequest request) {
        handleEventCorrectionUseCase.requestAgain(account, correctionId, request.content());
    }
}
