package com.ticketon.api.eventchange;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.eventchange.port.in.DrawNewFloorPlanUseCase;
import com.ticketon.application.eventchange.port.in.EventChangeRequestsUseCase;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.RequestPostponementUseCase;
import com.ticketon.application.eventchange.port.in.RequestVenueChangeUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 연기 · 장소 변경 신청(docs/04) — 운영진 누구나 신청하고 거둔다. 관리자가 승인해야 바뀐다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}")
@Tag(name = "연기 · 장소 변경 신청", description = "신청은 운영진, 승인은 관리자 (docs/04 \"회차 연기\", \"장소 변경\")")
public class EventChangeRequestController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String NOT_FOUND = " 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 없거나 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private static final String MOVE_REJECTIONS = " 이미 시작했거나 취소한 회차면 409 SESSION_ALREADY_STARTED · SESSION_ALREADY_CANCELLED, 새 일시가 지났으면 "
            + "409 SESSION_MOVE_IN_PAST, 지금과 같으면 409 SESSION_MOVE_SAME_AS_CURRENT, 겹치는 신청이 이미 기다리면 409 CHANGE_REQUEST_ALREADY_PENDING.";

    private final RequestPostponementUseCase requestPostponementUseCase;
    private final RequestVenueChangeUseCase requestVenueChangeUseCase;
    private final DrawNewFloorPlanUseCase drawNewFloorPlanUseCase;
    private final EventChangeRequestsUseCase eventChangeRequestsUseCase;

    public EventChangeRequestController(RequestPostponementUseCase requestPostponementUseCase,
            RequestVenueChangeUseCase requestVenueChangeUseCase, DrawNewFloorPlanUseCase drawNewFloorPlanUseCase,
            EventChangeRequestsUseCase eventChangeRequestsUseCase) {
        this.requestPostponementUseCase = requestPostponementUseCase;
        this.requestVenueChangeUseCase = requestVenueChangeUseCase;
        this.drawNewFloorPlanUseCase = drawNewFloorPlanUseCase;
        this.eventChangeRequestsUseCase = eventChangeRequestsUseCase;
    }

    @Operation(summary = "연기 신청 — 화면", description = "지금 일시와 함께 옮겨질 티켓 수." + NOT_FOUND)
    @GetMapping("/sessions/{sessionId}/postponement")
    public PostponementFormResponse postponementForm(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return PostponementFormResponse.from(requestPostponementUseCase.form(new EventSessionQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "연기 신청", description = "승인되면 같은 좌석과 QR로 날짜만 바뀌고, 이미 산 표는 공제 없이 취소할 수 있다." + MOVE_REJECTIONS + NOT_FOUND)
    @PostMapping("/sessions/{sessionId}/postponement")
    public EventChangeRequestedResponse requestPostponement(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody RequestPostponementRequest request) {
        return new EventChangeRequestedResponse(requestPostponementUseCase.request(request.toCommand(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "장소 변경 신청 — 화면", description = "지금 장소와 옮겨 가는 회차, 티켓 수, 승인이 필요한지." + NOT_FOUND)
    @GetMapping("/venue-change")
    public VenueChangeFormResponse venueChangeForm(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return VenueChangeFormResponse.from(requestVenueChangeUseCase.form(actingStaff, eventId));
    }

    @Operation(summary = "장소 변경 신청", description = "아직 끝나지 않은 회차가 모두 옮겨 간다. 일시도 바뀌면 함께 보낸다. 예매가 열리기 전이고 초대권이 없으면 승인이 필요 "
            + "없어 409 VENUE_CHANGE_NEEDS_NO_APPROVAL, 지금 장소와 같으면 409 VENUE_SAME_AS_CURRENT, 남은 회차가 없으면 409 NO_SESSION_TO_CHANGE."
            + " 배치도 다르면(newFloorPlan) 초안이 없을 때 409 NEW_FLOOR_PLAN_REQUIRED, 구역이 다르면 409 NEW_FLOOR_PLAN_ZONES_DIFFER, 자리가 모자라면 409 "
            + "NEW_FLOOR_PLAN_SHORT_OF_SEATS, 조정한 자리를 쓸 수 없으면 409 REASSIGNED_SEAT_NOT_USABLE."
            + MOVE_REJECTIONS + NOT_FOUND)
    @PostMapping("/venue-change")
    public EventChangeRequestedResponse requestVenueChange(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody RequestVenueChangeRequest request) {
        return new EventChangeRequestedResponse(requestVenueChangeUseCase.request(request.toCommand(actingStaff, eventId)));
    }

    @Operation(summary = "새 배치도 그리기 시작", description = "좌석 배치가 다른 곳으로 옮길 때 지금 배치도를 복사한 초안을 만든다. 고치던 초안이 있으면 그것을 돌려준다. 초안은 행사 "
            + "만들기의 배치도 API로 고치고 행사 목록에는 보이지 않는다. 첫 회차가 시작했으면 409 FLOOR_PLAN_CHANGE_CLOSED." + NOT_FOUND)
    @PostMapping("/venue-change/floor-plan")
    public FloorPlanDraftResponse startFloorPlan(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return new FloorPlanDraftResponse(drawNewFloorPlanUseCase.start(actingStaff, eventId));
    }

    @Operation(summary = "새 배치도와 재배정 안", description = "같은 구역에서 일행은 붙여서, 원래 앞자리였던 사람부터 새 앞자리에 앉힌 안." + NOT_FOUND)
    @GetMapping("/venue-change/floor-plan")
    public NewFloorPlanResponse previewFloorPlan(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return NewFloorPlanResponse.from(drawNewFloorPlanUseCase.preview(actingStaff, eventId));
    }

    @Operation(summary = "승인을 기다리는 신청", description = "예매 현황의 안내에 쓴다." + NOT_FOUND)
    @GetMapping("/change-requests")
    public PendingEventChangesResponse pending(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return PendingEventChangesResponse.from(eventChangeRequestsUseCase.pending(actingStaff, eventId));
    }

    @Operation(summary = "신청 취소", description = "승인 전에만 거둔다. 이미 처리했거나 거뒀으면 409 CHANGE_REQUEST_ALREADY_CLOSED, 이 행사의 신청이 아니면 404 "
            + "CHANGE_REQUEST_NOT_FOUND." + NOT_FOUND)
    @DeleteMapping("/change-requests/{requestId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId) {
        eventChangeRequestsUseCase.withdraw(actingStaff, eventId, requestId);
    }
}
