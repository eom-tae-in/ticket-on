package com.ticketon.api.checkin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.checkin.port.in.CheckinDevice;
import com.ticketon.application.checkin.port.in.CheckinDevice.StaffEvent;
import com.ticketon.application.checkin.port.in.OpenCheckinDeskUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.error.RuleViolationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 검표 화면의 머리와 입구 선택. 고른 값은 유스케이스가 확인한 뒤에만 이 기기의 세션에 둔다. */
@RestController
@RequestMapping("/api/checkin")
@Tag(name = "검표 화면", description = "검표 계정과 운영진이 함께 쓰는 검표 화면 — 행사와 입구 (docs/10, docs/13 \"4. 검표\")")
public class CheckinDeskController {

    private static final String CLOSED = " 마지막 회차가 끝났으면 409 CHECKIN_CLOSED.";

    private final OpenCheckinDeskUseCase openCheckinDeskUseCase;

    public CheckinDeskController(OpenCheckinDeskUseCase openCheckinDeskUseCase) {
        this.openCheckinDeskUseCase = openCheckinDeskUseCase;
    }

    @Operation(summary = "검표 화면 보기", description = "행사 · 지금 회차 · 입구 목록과 이 기기가 고른 입구. 운영진이 행사를 고르지 않았으면 409 "
            + "CHECKIN_EVENT_NOT_CHOSEN." + CLOSED)
    @GetMapping("/desk")
    public CheckinDeskResponse desk(@CurrentAccount AccountRef account, HttpServletRequest httpRequest) {
        return CheckinDeskResponse.from(openCheckinDeskUseCase.open(CheckinDeviceSession.of(account, httpRequest)));
    }

    @Operation(summary = "검표할 행사 고르기 (운영진)", description = "주최 화면의 [검표 화면 열기]가 부른다. 검표 계정으로 로그인한 기기면 409 "
            + "CHECKIN_EVENT_FIXED, 그 주최자의 운영진이 아니면 403, 그 주최자의 행사가 아니면 404." + CLOSED)
    @PutMapping("/event")
    public CheckinDeskResponse chooseEvent(@CurrentAccount AccountRef account, @Valid @RequestBody ChooseCheckinEventRequest request,
            HttpServletRequest httpRequest) {
        CheckinDevice device = CheckinDeviceSession.of(account, httpRequest);
        if (!device.isStaff()) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_EVENT_FIXED, account.principalName());
        }
        StaffEvent chosen = new StaffEvent(request.organizerId(), request.eventId());
        openCheckinDeskUseCase.open(new CheckinDevice(account, chosen, device.entranceId()));
        CheckinDeviceSession.chooseEvent(httpRequest, chosen);
        return desk(account, httpRequest);
    }

    @Operation(summary = "입구 고르기", description = "이 기기에만 적용되고 언제든 바꾼다. 바꾸기 전에 찍은 것은 이전 입구로 남는다. 없거나 지운 입구면 409 "
            + "CHECKIN_ENTRANCE_NOT_CHOSEN." + CLOSED)
    @PutMapping("/entrance")
    public CheckinDeskResponse chooseEntrance(@CurrentAccount AccountRef account, @Valid @RequestBody ChooseCheckinEntranceRequest request,
            HttpServletRequest httpRequest) {
        CheckinDevice device = CheckinDeviceSession.of(account, httpRequest);
        CheckinDeskResponse desk = CheckinDeskResponse.from(
                openCheckinDeskUseCase.open(new CheckinDevice(account, device.staffEvent(), request.entranceId())));
        if (desk.selectedEntranceId() == null) {
            throw new RuleViolationException(CheckinErrorCode.CHECKIN_ENTRANCE_NOT_CHOSEN, "입구 " + request.entranceId());
        }
        CheckinDeviceSession.chooseEntrance(httpRequest, request.entranceId());
        return desk;
    }
}
