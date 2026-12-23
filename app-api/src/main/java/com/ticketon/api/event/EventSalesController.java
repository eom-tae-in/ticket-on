package com.ticketon.api.event;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.event.port.in.GetEventSalesQuery;
import com.ticketon.application.event.port.in.GetEventSalesUseCase;
import com.ticketon.application.event.port.in.PauseSalesCommand;
import com.ticketon.application.event.port.in.PauseSalesUseCase;
import com.ticketon.application.event.port.in.ResumeSalesCommand;
import com.ticketon.application.event.port.in.ResumeSalesUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 행사 운영의 판매 중단 · 재개(docs/04 "판매 중단"). 운영진 누구나 한다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/sales")
@Tag(name = "행사 — 판매 중단 · 재개", description = "행사 운영의 판매 상태 · 판매 중단 · 재개 — 운영진 누구나 (docs/04 \"판매 중단\")")
public class EventSalesController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = "그 주최자에 지금 소속된 운영진이 아니면(없는 주최자 · 승인 전인 주최자도) 403 NOT_ORGANIZER_STAFF, "
            + "활동 중인 주최자가 아니면 403 ORGANIZER_NOT_ACTIVE. 없거나 지운 행사, 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private final GetEventSalesUseCase getEventSalesUseCase;
    private final PauseSalesUseCase pauseSalesUseCase;
    private final ResumeSalesUseCase resumeSalesUseCase;

    public EventSalesController(GetEventSalesUseCase getEventSalesUseCase, PauseSalesUseCase pauseSalesUseCase,
            ResumeSalesUseCase resumeSalesUseCase) {
        this.getEventSalesUseCase = getEventSalesUseCase;
        this.pauseSalesUseCase = pauseSalesUseCase;
        this.resumeSalesUseCase = resumeSalesUseCase;
    }

    @Operation(summary = "판매 상태 보기", description = "지금 시각을 반영한 행사 상태와 [판매 중단] · [재개] 버튼의 상태를 돌려준다. " + REJECTIONS)
    @GetMapping
    public EventSalesResponse get(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventSalesResponse.from(getEventSalesUseCase.get(new GetEventSalesQuery(actingStaff, eventId)));
    }

    @Operation(summary = "판매 중단", description = "신규 예매만 멈춘다. 기존 예매는 그대로이고 행사는 목록에 남는다. 사유가 50자를 넘거나 줄바꿈이 있으면 "
            + "400. 이미 멈췄으면 409 SALES_ALREADY_PAUSED, 판매 중이 아니면 409 SALES_NOT_PAUSABLE. " + REJECTIONS + " 운영진 조작 기록에 남는다.")
    @PostMapping("/pause")
    public EventSalesResponse pause(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody PauseSalesRequest request) {
        return EventSalesResponse.from(pauseSalesUseCase.pause(new PauseSalesCommand(actingStaff, eventId, request.toReason())));
    }

    @Operation(summary = "판매 재개", description = "멈춘 판매를 다시 연다. 관리자 조치로 멈췄으면 409 SALES_HELD_BY_ADMIN, 판매가 끝났으면 409 "
            + "SALES_ALREADY_CLOSED, 판매 중단이 아니면 409 SALES_NOT_PAUSED. " + REJECTIONS + " 운영진 조작 기록에 남는다.")
    @PostMapping("/resume")
    public EventSalesResponse resume(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventSalesResponse.from(resumeSalesUseCase.resume(new ResumeSalesCommand(actingStaff, eventId)));
    }
}
