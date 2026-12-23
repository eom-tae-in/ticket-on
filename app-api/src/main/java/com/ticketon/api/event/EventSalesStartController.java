package com.ticketon.api.event;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.event.port.in.IssueEventPreviewLinkCommand;
import com.ticketon.application.event.port.in.IssueEventPreviewLinkUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.pricing.port.in.GetSalesStartGapsQuery;
import com.ticketon.application.pricing.port.in.GetSalesStartGapsUseCase;
import com.ticketon.application.pricing.port.in.StartSalesCommand;
import com.ticketon.application.pricing.port.in.StartSalesUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 위저드 7단계 — 검토 · 관객 화면 미리보기 → 판매 시작(docs/03 "행사 만들기 위저드"). 운영진 누구나 한다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}")
@Tag(name = "행사 — 판매 시작", description = "위저드 7단계의 검토 · 미리보기 링크 · 판매 시작 — 운영진 누구나 (docs/03 \"행사 만들기 위저드\")")
public class EventSalesStartController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = "그 주최자에 지금 소속된 운영진이 아니면(없는 주최자 · 승인 전인 주최자도) 403 NOT_ORGANIZER_STAFF, "
            + "활동 중인 주최자가 아니면 403 ORGANIZER_NOT_ACTIVE. 없거나 지운 행사, 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private final GetSalesStartGapsUseCase getSalesStartGapsUseCase;
    private final StartSalesUseCase startSalesUseCase;
    private final IssueEventPreviewLinkUseCase issueEventPreviewLinkUseCase;

    public EventSalesStartController(GetSalesStartGapsUseCase getSalesStartGapsUseCase, StartSalesUseCase startSalesUseCase,
            IssueEventPreviewLinkUseCase issueEventPreviewLinkUseCase) {
        this.getSalesStartGapsUseCase = getSalesStartGapsUseCase;
        this.startSalesUseCase = startSalesUseCase;
        this.issueEventPreviewLinkUseCase = issueEventPreviewLinkUseCase;
    }

    @Operation(summary = "판매 시작 전 검토", description = "판매를 시작하기에 빠진 것을 고치러 갈 단계와 함께 모두 돌려준다. 아무것도 바꾸지 않는다. "
            + REJECTIONS)
    @GetMapping("/sales-start")
    public SalesStartReviewResponse review(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return SalesStartReviewResponse.from(getSalesStartGapsUseCase.get(new GetSalesStartGapsQuery(actingStaff, eventId)));
    }

    @Operation(summary = "판매 시작", description = "빠진 것이 없으면 판매 대기로 넘긴다. 오픈 시각이 비었거나 지났으면 바로 판매 중이 된다. 빠진 것이 "
            + "있으면 200에 started: false와 목록을 돌려주고 아무것도 바꾸지 않는다. 이미 시작했으면 409 SALES_ALREADY_STARTED. " + REJECTIONS
            + " 시작했으면 변경 이력의 첫 버전과 운영진 조작 기록이 남는다.")
    @PostMapping("/sales-start")
    public StartSalesResponse start(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return StartSalesResponse.from(startSalesUseCase.start(new StartSalesCommand(actingStaff, eventId)));
    }

    @Operation(summary = "미리보기 링크", description = "관객 화면을 미리 보는 링크의 열쇠를 돌려준다. 처음 부르면 만들고, 다시 불러도 같은 열쇠다. 이 "
            + "링크로는 예매되지 않는다. " + REJECTIONS)
    @PostMapping("/preview-link")
    public EventPreviewLinkResponse issuePreviewLink(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventPreviewLinkResponse.from(issueEventPreviewLinkUseCase.issue(new IssueEventPreviewLinkCommand(actingStaff, eventId)));
    }
}
