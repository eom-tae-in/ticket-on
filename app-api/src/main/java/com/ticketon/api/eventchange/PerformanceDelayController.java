package com.ticketon.api.eventchange;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayCommand;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayUseCase;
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

/** 공연 지연 처리(docs/08 "공연 지연") — 소유자만, 회차마다 한 번. 티켓은 그대로 유효하다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/delay")
@Tag(name = "공연 지연", description = "30분 이상 늦게 시작한 회차의 환급 — 소유자만 (docs/08)")
public class PerformanceDelayController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = " 시작 전이면 409 SESSION_NOT_STARTED, 이미 처리했으면 409 DELAY_ALREADY_HANDLED, 취소 · 중단한 회차면 409 "
            + "SESSION_ALREADY_CANCELLED · INTERRUPTION_ALREADY_HANDLED, 행사가 끝난 지 30일이 지났으면 409 DELAY_HANDLING_CLOSED, 정산이 끝났으면 409 "
            + "EVENT_ALREADY_SETTLED, 소유자가 아니면 403 OWNER_ONLY_ACTION, 없는 행사 · 회차면 404 EVENT_NOT_FOUND · SESSION_NOT_FOUND.";

    private final HandlePerformanceDelayUseCase handlePerformanceDelayUseCase;

    public PerformanceDelayController(HandlePerformanceDelayUseCase handlePerformanceDelayUseCase) {
        this.handlePerformanceDelayUseCase = handlePerformanceDelayUseCase;
    }

    @Operation(summary = "확인", description = "언제부터 시작했어야 처리하는지와 입장한 티켓에 돌려줄 금액." + REJECTIONS)
    @GetMapping
    public DelayImpactResponse preview(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return DelayImpactResponse.from(handlePerformanceDelayUseCase.preview(new EventSessionQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "처리", description = "입장한 티켓마다 입장료의 10%(묶음권은 그날 몫의 10%)를 돌려준다. 30분보다 덜 늦었으면 409 DELAY_TOO_SHORT, 실제 "
            + "시작이 예정 시작과 지금 사이가 아니면 409 ACTUAL_START_OUT_OF_RANGE, 입장한 티켓이 없으면 409 NO_ENTERED_TICKET." + REJECTIONS)
    @PostMapping
    public DelayRefundResponse handle(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody HandlePerformanceDelayRequest request) {
        return DelayRefundResponse.from(handlePerformanceDelayUseCase.handle(
                new HandlePerformanceDelayCommand(actingStaff, eventId, sessionId, request.actualStart().toInstant())));
    }
}
