package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ManageEventPageUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 행사 페이지 내리기와 다시 올리기 — 관리자만 한다. 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/events/{eventId}/page")
@Tag(name = "행사 페이지 내리기", description = "산 표는 그대로 유효하고 환불하지 않는다 (docs/01 \"행사 페이지 내리기\")")
public class EventPageController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final ManageEventPageUseCase manageEventPageUseCase;

    public EventPageController(ManageEventPageUseCase manageEventPageUseCase) {
        this.manageEventPageUseCase = manageEventPageUseCase;
    }

    @Operation(summary = "내리기", description = "판매도 멈추고 주최자는 재개하지 못한다. 운영진과, 남은 공연이 있으면 산 사람에게 메일을 보낸다. 기다리는 신고는 닫힌다. 이미 내렸으면 "
            + "409 EVENT_PAGE_ALREADY_TAKEN_DOWN, 작성 중이면 409 EVENT_PAGE_NOT_PUBLISHED.")
    @PostMapping("/takedown")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void takeDown(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @Valid @RequestBody AdminActionReasonRequest request) {
        manageEventPageUseCase.takeDown(account, eventId, request.reason());
    }

    @Operation(summary = "다시 올리기", description = "판매는 멈춘 그대로이고 주최자가 재개한다. 내려가 있지 않으면 409 EVENT_PAGE_NOT_TAKEN_DOWN.")
    @PostMapping("/restoration")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restore(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        manageEventPageUseCase.restore(account, eventId);
    }
}
