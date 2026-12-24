package com.ticketon.api.eventchange;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.eventchange.port.in.CancelEventCommand;
import com.ticketon.application.eventchange.port.in.CancelEventUseCase;
import com.ticketon.application.eventchange.port.in.CancelSessionCommand;
import com.ticketon.application.eventchange.port.in.CancelSessionUseCase;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.InterruptPerformanceCommand;
import com.ticketon.application.eventchange.port.in.InterruptPerformanceUseCase;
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

/** 회차 취소 · 행사 취소 · 공연 중단(docs/04 "회차 취소" "행사 취소", docs/08 "공연 중단"). 셋 다 소유자만 하고 되돌릴 수 없다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}")
@Tag(name = "행사 취소 · 중단", description = "회차 취소 · 행사 취소 · 공연 중단 — 소유자만 (docs/04, docs/08)")
public class EventCancellationController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = " 소유자가 아니면 403 OWNER_ONLY_ACTION, 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 활동 중인 주최자가 "
            + "아니면 403 ORGANIZER_NOT_ACTIVE, 없거나 다른 주최자의 행사면 404 EVENT_NOT_FOUND, 없는 회차면 404 SESSION_NOT_FOUND, 작성 중이거나 "
            + "끝난 행사면 409 EVENT_NOT_CANCELLABLE.";

    private static final String SETTLING = " 환불과 배상은 바로 저장하고, 결제 업체의 환불과 알림은 이어서 나간다. 불가항력이면 까닭이 있어야 하고(없으면 409 "
            + "FORCE_MAJEURE_EXPLANATION_REQUIRED) 배상은 관리자가 확인할 때까지 보류한다. 운영진 조작 기록에 남는다.";

    private final CancelSessionUseCase cancelSessionUseCase;
    private final CancelEventUseCase cancelEventUseCase;
    private final InterruptPerformanceUseCase interruptPerformanceUseCase;

    public EventCancellationController(CancelSessionUseCase cancelSessionUseCase, CancelEventUseCase cancelEventUseCase,
            InterruptPerformanceUseCase interruptPerformanceUseCase) {
        this.cancelSessionUseCase = cancelSessionUseCase;
        this.cancelEventUseCase = cancelEventUseCase;
        this.interruptPerformanceUseCase = interruptPerformanceUseCase;
    }

    @Operation(summary = "회차 취소 — 비교", description = "이 회차 예매자와 다른 회차에 남은 자리, 돌려줄 금액, 취소한 뒤 행사가 어떻게 되는지. 이미 시작한 회차면 409 "
            + "SESSION_ALREADY_STARTED, 이미 취소했으면 409 SESSION_ALREADY_CANCELLED." + REJECTIONS)
    @GetMapping("/sessions/{sessionId}/cancellation")
    public SessionCancellationImpactResponse previewSession(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return SessionCancellationImpactResponse.from(cancelSessionUseCase.preview(new EventSessionQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "회차 취소", description = "그 회차의 예매자를 모두 환불한다. 행사명이 다르면 409 EVENT_TITLE_MISMATCH, 이미 시작한 회차면 409 "
            + "SESSION_ALREADY_STARTED, 이미 취소했으면 409 SESSION_ALREADY_CANCELLED." + SETTLING + REJECTIONS)
    @PostMapping("/sessions/{sessionId}/cancellation")
    public CancellationResponse cancelSession(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody CancelRequest request) {
        return CancellationResponse.from(cancelSessionUseCase.cancel(
                new CancelSessionCommand(actingStaff, eventId, sessionId, request.toCancellation(), request.eventTitle())));
    }

    @Operation(summary = "행사 취소 — 확인", description = "취소할 회차 수와 돌려줄 금액. 시작하지 않은 회차가 없으면 409 NO_SESSION_TO_CANCEL." + REJECTIONS)
    @GetMapping("/cancellation")
    public EventCancellationImpactResponse previewEvent(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventCancellationImpactResponse.from(cancelEventUseCase.preview(actingStaff, eventId));
    }

    @Operation(summary = "행사 취소", description = "시작하지 않은 회차를 모두 취소하고 그 예매자를 환불한다. 이미 공연한 회차는 그대로 정산한다. 행사명이 다르면 409 "
            + "EVENT_TITLE_MISMATCH, 시작하지 않은 회차가 없으면 409 NO_SESSION_TO_CANCEL." + SETTLING + REJECTIONS)
    @PostMapping("/cancellation")
    public CancellationResponse cancelEvent(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody CancelRequest request) {
        return CancellationResponse.from(cancelEventUseCase.cancel(
                new CancelEventCommand(actingStaff, eventId, request.toCancellation(), request.eventTitle())));
    }

    @Operation(summary = "공연 중단 — 확인", description = "언제까지 멈췄어야 처리하는지와 돌려줄 금액. 시작 전이면 409 SESSION_NOT_STARTED, 종료 시각이 없으면 409 "
            + "SESSION_END_TIME_REQUIRED, 이미 처리했으면 409 INTERRUPTION_ALREADY_HANDLED, 정산이 끝났으면 409 EVENT_ALREADY_SETTLED." + REJECTIONS)
    @GetMapping("/sessions/{sessionId}/interruption")
    public InterruptionImpactResponse previewInterruption(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return InterruptionImpactResponse.from(interruptPerformanceUseCase.preview(new EventSessionQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "공연 중단 처리", description = "예정 시간의 절반 이하만 하고 멈춘 회차의 유효한 티켓을 입장했는지와 상관없이 모두 환불한다. 절반을 넘게 공연했으면 409 "
            + "INTERRUPTION_AFTER_HALF, 멈춘 시각이 시작과 지금 사이가 아니면 409 STOPPED_TIME_OUT_OF_RANGE. 나머지 거절은 확인과 같다." + SETTLING
            + REJECTIONS)
    @PostMapping("/sessions/{sessionId}/interruption")
    public CancellationResponse interrupt(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody InterruptPerformanceRequest request) {
        return CancellationResponse.from(interruptPerformanceUseCase.interrupt(new InterruptPerformanceCommand(actingStaff, eventId, sessionId,
                request.stoppedAt().toInstant(), request.toCancellation())));
    }
}
