package com.ticketon.api.stats;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.stats.port.in.GetEntryStatusQuery;
import com.ticketon.application.stats.port.in.GetEntryStatusUseCase;
import com.ticketon.application.stats.port.in.GetTodayEntrancesUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/entry-status")
@Tag(name = "입장 현황", description = "입장률 · 입구별 · 시간대별 · 강제 통과 · 티켓 없이 입장 — 운영진만 (docs/11 \"입장 현황\")")
public class EntryStatusController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final GetEntryStatusUseCase getEntryStatusUseCase;
    private final GetTodayEntrancesUseCase getTodayEntrancesUseCase;

    public EntryStatusController(GetEntryStatusUseCase getEntryStatusUseCase, GetTodayEntrancesUseCase getTodayEntrancesUseCase) {
        this.getEntryStatusUseCase = getEntryStatusUseCase;
        this.getTodayEntrancesUseCase = getTodayEntrancesUseCase;
    }

    @Operation(summary = "입장 현황 보기", description = "한 회차의 입장 숫자와 목록. sessionId를 비우면 가장 최근에 검표가 열린 회차다. 목록에는 시각 · 입구 · "
            + "좌석만 있고 누가 산 표인지는 없다. 행사가 끝나고 30일이 지나면 목록은 비고 숫자만 남는다. 없는 회차면 404 SESSION_NOT_FOUND.")
    @GetMapping
    public EntryStatusResponse get(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @RequestParam(required = false) @Positive(message = INVALID_ID_MESSAGE) Long sessionId) {
        return EntryStatusResponse.from(getEntryStatusUseCase.get(new GetEntryStatusQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "오늘 입구별 입장", description = "오늘 회차에 입구마다 들어온 티켓 수. 아무도 안 들어온 입구는 없다.")
    @GetMapping("/today-entrances")
    public TodayEntrancesResponse todayEntrances(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return TodayEntrancesResponse.from(getTodayEntrancesUseCase.todayEntrances(actingStaff, eventId));
    }
}
