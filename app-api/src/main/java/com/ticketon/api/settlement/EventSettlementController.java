package com.ticketon.api.settlement;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.settlement.port.in.GetEventSettlementUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 주최 관리 — 정산. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/settlement")
@Tag(name = "정산", description = "판매 집계와 정산 내역 — 운영진만 (docs/11 \"정산\")")
public class EventSettlementController {

    private final GetEventSettlementUseCase getEventSettlementUseCase;

    public EventSettlementController(GetEventSettlementUseCase getEventSettlementUseCase) {
        this.getEventSettlementUseCase = getEventSettlementUseCase;
    }

    @Operation(summary = "정산 보기", description = "행사가 끝나기 전에도 지금까지의 금액과 일정으로 센 예정일을 준다. 정산 예정일은 행사 종료(모두 취소됐으면 취소) 후 "
            + "영업일 7일이다. 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 없거나 지운 행사 · 다른 주최자의 행사면 404 EVENT_NOT_FOUND.")
    @GetMapping
    public EventSettlementResponse get(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = "형식이 올바르지 않습니다.") long eventId) {
        return EventSettlementResponse.from(getEventSettlementUseCase.get(actingStaff, eventId));
    }
}
