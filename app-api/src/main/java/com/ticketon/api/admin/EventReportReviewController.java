package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.HandleEventCorrectionUseCase;
import com.ticketon.application.admin.port.in.HandleEventReportsUseCase;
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

/** 신고 처리 — 처리 목록의 신고(EVENT_REPORT)다. 한 행사의 신고를 함께 처리한다. 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/events/{eventId}")
@Tag(name = "신고 처리", description = "신고자에게는 결과 한 줄만, 주최자에게는 조치할 때만 알린다 (docs/01 \"신고\")")
public class EventReportReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final HandleEventReportsUseCase handleEventReportsUseCase;
    private final HandleEventCorrectionUseCase handleEventCorrectionUseCase;

    public EventReportReviewController(HandleEventReportsUseCase handleEventReportsUseCase,
            HandleEventCorrectionUseCase handleEventCorrectionUseCase) {
        this.handleEventReportsUseCase = handleEventReportsUseCase;
        this.handleEventCorrectionUseCase = handleEventCorrectionUseCase;
    }

    @Operation(summary = "신고 처리 화면", description = "기다리는 신고와 행사의 변경 이력. 기다리는 신고가 없으면 404 EVENT_REPORT_NOT_FOUND.")
    @GetMapping("/reports")
    public EventReportsReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventReportsReviewResponse.from(handleEventReportsUseCase.get(account, eventId));
    }

    @Operation(summary = "신고 닫기", description = "문제가 없거나 다른 곳에서 조치했을 때. 신고자에게 결과 한 줄을 보낸다. 기다리는 신고가 없으면 404 EVENT_REPORT_NOT_FOUND.")
    @PostMapping("/reports/closing")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @Valid @RequestBody CloseEventReportsRequest request) {
        handleEventReportsUseCase.close(account, eventId, request.result().toStatus());
    }

    @Operation(summary = "수정 요청", description = "운영진에게 메일을 보내고 행사 운영 화면 위에 띄운다. 기다리는 신고는 닫힌다. 판매가 끝나 고칠 수 없으면 409 "
            + "CORRECTION_NOT_POSSIBLE, 기한이 지난 날이면 409 CORRECTION_DUE_DATE_IN_PAST.")
    @PostMapping("/corrections")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void requestCorrection(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @Valid @RequestBody EventCorrectionRequestRequest request) {
        handleEventCorrectionUseCase.request(request.toCommand(account, eventId));
    }
}
