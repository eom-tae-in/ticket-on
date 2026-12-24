package com.ticketon.api.eventchange;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.eventchange.port.in.AnnouncePerformerChangeUseCase;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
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

/** 출연자 변경 알림(docs/04 "출연자 변경") — 소유자만. 공연은 그대로 하고, 이미 산 관객에게 공제 없는 취소와 배상 권리가 생긴다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/performer-change")
@Tag(name = "출연자 변경 알림", description = "주요 출연자가 바뀐 회차를 알린다 — 소유자만 (docs/04)")
public class PerformerChangeController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String REJECTIONS = " 회차가 시작했거나 종일형의 그날 운영이 끝났으면 409 PERFORMER_CHANGE_CLOSED, 취소한 회차면 409 "
            + "SESSION_ALREADY_CANCELLED, 소유자가 아니면 403 OWNER_ONLY_ACTION, 없는 행사 · 회차면 404 EVENT_NOT_FOUND · SESSION_NOT_FOUND.";

    private final AnnouncePerformerChangeUseCase announcePerformerChangeUseCase;

    public PerformerChangeController(AnnouncePerformerChangeUseCase announcePerformerChangeUseCase) {
        this.announcePerformerChangeUseCase = announcePerformerChangeUseCase;
    }

    @Operation(summary = "보내기 전에 보는 것", description = "그 회차의 지금 출연과 알림을 받을 사람 수." + REJECTIONS)
    @GetMapping
    public PerformerChangePreviewResponse preview(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return PerformerChangePreviewResponse.from(announcePerformerChangeUseCase.preview(new EventSessionQuery(actingStaff, eventId, sessionId)));
    }

    @Operation(summary = "알림 보내기", description = "이미 산 표에 공제 없는 취소와 10% 배상이 붙고(묶음권은 그날만 포기할 수 있다), 예매자에게 메일과 문자, 초대권 받은 "
            + "사람에게 발권한 수단으로 알린다. 출연 칸이 있는 회차인데 바뀐 출연이 없으면 409 CHANGED_PERFORMERS_REQUIRED." + REJECTIONS)
    @PostMapping
    public PerformerChangeAnnouncedResponse announce(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody AnnouncePerformerChangeRequest request) {
        return PerformerChangeAnnouncedResponse.from(announcePerformerChangeUseCase.announce(request.toCommand(actingStaff, eventId, sessionId)));
    }
}
