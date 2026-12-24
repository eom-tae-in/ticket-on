package com.ticketon.api.inventory;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.inventory.port.in.ChangeSeatExclusionUseCase;
import com.ticketon.application.inventory.port.in.ChangeStaffReservationUseCase;
import com.ticketon.application.inventory.port.in.GetStaffSeatsQuery;
import com.ticketon.application.inventory.port.in.GetStaffSeatsUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관계자석 — 지정형의 판매 제외 좌석과 수량형의 관계자 확보 수(docs/02 "판매 제외는 회차 단위입니다", docs/09 "관계자석 확보"). 주최 관리 경로 규약을
 * 따른다. 운영진 누구나 한다.
 */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats")
@Tag(name = "관계자석", description = "회차마다 판매에서 빼 두는 좌석과 수량형 구역의 관계자 확보 수 — 운영진 누구나 (docs/02 \"판매 제외는 회차 "
        + "단위입니다\", docs/09 \"관계자석 확보\")")
public class StaffSeatController {

    static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = "그 주최자에 지금 소속된 운영진이 아니면(없는 주최자 · 승인 전인 주최자도) 403 NOT_ORGANIZER_STAFF, "
            + "활동 중인 주최자가 아니면 403 ORGANIZER_NOT_ACTIVE. 없거나 지운 행사, 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private static final String SESSION_RULES = "회차를 비우면 전 회차(끝났거나 취소된 회차는 뺀다)에 한꺼번에 건다. 한 회차에서라도 막히면 어느 "
            + "회차도 바꾸지 않는다. 행사에 없는 회차면 404 SESSION_NOT_FOUND, 끝났거나 취소된 회차를 고르면 409 SESSION_FINISHED_FOR_STAFF_SEATS, "
            + "정할 회차가 하나도 없으면 409 NO_SESSION_FOR_STAFF_SEATS. 판매가 끝난 행사는 409 EDIT_LOCKED_AFTER_SALES_CLOSED, 지난 행사는 409 "
            + "EDIT_LOCKED_FOR_PAST_EVENT.";

    private final GetStaffSeatsUseCase getStaffSeatsUseCase;
    private final ChangeSeatExclusionUseCase changeSeatExclusionUseCase;
    private final ChangeStaffReservationUseCase changeStaffReservationUseCase;

    public StaffSeatController(GetStaffSeatsUseCase getStaffSeatsUseCase, ChangeSeatExclusionUseCase changeSeatExclusionUseCase,
            ChangeStaffReservationUseCase changeStaffReservationUseCase) {
        this.getStaffSeatsUseCase = getStaffSeatsUseCase;
        this.changeSeatExclusionUseCase = changeSeatExclusionUseCase;
        this.changeStaffReservationUseCase = changeStaffReservationUseCase;
    }

    @Operation(summary = "회차별 관계자석 보기", description = "끝나지 않았고 취소되지 않은 회차마다 판매 제외 좌석 · 초대권이 걸린 좌석 · 지금 판매 "
            + "제외할 수 없는 좌석과 수량형 구역의 관계자 확보 수를 돌려준다. 회차가 없으면 빈 목록이다. " + REJECTIONS)
    @GetMapping
    public StaffSeatsResponse get(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return StaffSeatsResponse.from(getStaffSeatsUseCase.get(new GetStaffSeatsQuery(actingStaff, eventId)));
    }

    @Operation(summary = "판매 제외 좌석 정하기 · 풀기", description = "고른 좌석을 판매에서 빼거나 다시 판매로 돌리고 바꾼 뒤의 회차별 관계자석을 "
            + "돌려준다. 팔렸거나 일반 좌석에 초대권이 걸린 좌석을 빼면 409 TICKETED_SEAT_NOT_EXCLUDABLE, 관객이 예매 중이면 409 "
            + "HELD_SEAT_NOT_EXCLUDABLE, 초대권이 걸린 관계자석을 풀면 409 INVITED_SEAT_EXCLUSION_LOCKED. 도면에 없는 좌석이면 404. "
            + SESSION_RULES + " " + REJECTIONS + " 바뀌었으면 운영진 조작 기록에 남는다.")
    @PutMapping("/exclusion")
    public StaffSeatsResponse changeExclusion(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody ChangeSeatExclusionRequest request) {
        return StaffSeatsResponse.from(changeSeatExclusionUseCase.change(request.toCommand(actingStaff, eventId)));
    }

    @Operation(summary = "관계자 확보 수 정하기", description = "수량형 구역에서 관객에게 팔지 않고 관계자용으로 빼 둘 자리 수를 정하고 바꾼 뒤의 "
            + "회차별 관계자석을 돌려준다. 발권한 초대권 수보다 줄이면 409 STAFF_RESERVATION_BELOW_INVITED, 남은 자리보다 많이 늘리면 409 "
            + "STAFF_RESERVATION_EXCEEDS_REMAINING. 도면에 없는 구역이면 404 ZONE_NOT_FOUND, 지정형 구역이면 404 INVENTORY_ZONE_NOT_FOUND. "
            + SESSION_RULES + " " + REJECTIONS + " 바뀌었으면 운영진 조작 기록에 남는다.")
    @PutMapping("/reservation")
    public StaffSeatsResponse changeReservation(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody ChangeStaffReservationRequest request) {
        return StaffSeatsResponse.from(changeStaffReservationUseCase.change(request.toCommand(actingStaff, eventId)));
    }
}
