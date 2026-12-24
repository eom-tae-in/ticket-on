package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ReviewEventChangeUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.RejectionReason;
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

/** 연기 · 장소 변경 승인 — 관리자 영역(/api/admin)이라 관리자로 로그인해야 열린다. 승인과 반려는 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/event-change-requests/{requestId}")
@Tag(name = "연기 · 장소 변경 승인", description = "처리 목록의 '연기 · 장소 변경 승인' (docs/04 \"회차 연기\", \"장소 변경\")")
public class EventChangeReviewController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = " 없는 신청이면 404 CHANGE_REQUEST_NOT_FOUND, 이미 처리했으면 409 CHANGE_REQUEST_ALREADY_CLOSED.";

    private final ReviewEventChangeUseCase reviewEventChangeUseCase;

    public EventChangeReviewController(ReviewEventChangeUseCase reviewEventChangeUseCase) {
        this.reviewEventChangeUseCase = reviewEventChangeUseCase;
    }

    @Operation(summary = "승인 화면", description = "처리 목록의 EVENT_CHANGE_REQUEST 항목(대상 id). 이미 처리한 신청도 결과와 함께 본다. 없는 신청이면 404 "
            + "CHANGE_REQUEST_NOT_FOUND.")
    @GetMapping
    public EventChangeReviewResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId) {
        return EventChangeReviewResponse.from(reviewEventChangeUseCase.get(account, requestId));
    }

    @Operation(summary = "승인", description = "일정과 장소를 바꾸고 예매자 모두에게 메일과 문자를 보낸다. 이미 산 표는 공제 없이 취소할 수 있다. 신청한 뒤에 그 회차가 시작했거나 새 "
            + "일시가 지났거나 다른 회차와 겹치게 됐으면 409로 거절되니 반려한다." + REJECTIONS)
    @PostMapping("/approval")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void approve(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId) {
        reviewEventChangeUseCase.approve(account, requestId);
    }

    @Operation(summary = "반려", description = "일정과 장소는 그대로 두고 사유를 주최자에게 메일로 알린다." + REJECTIONS)
    @PostMapping("/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId,
            @Valid @RequestBody RejectEventChangeRequest request) {
        reviewEventChangeUseCase.reject(account, requestId, RejectionReason.of(request.reason()));
    }
}
