package com.ticketon.api.event;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.event.port.in.EventCorrectionsUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 주최자가 받은 관리자의 수정 요청 — 행사 운영 화면 위에 띄운다(docs/01 "수정 요청"). */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/corrections")
@Tag(name = "관리자의 수정 요청", description = "운영진이 고치고 [수정 완료]로 알린다 (docs/01 \"수정 요청\")")
public class EventCorrectionController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";
    private static final String NOT_FOUND = " 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 없거나 다른 주최자의 행사면 404 EVENT_NOT_FOUND.";

    private final EventCorrectionsUseCase eventCorrectionsUseCase;

    public EventCorrectionController(EventCorrectionsUseCase eventCorrectionsUseCase) {
        this.eventCorrectionsUseCase = eventCorrectionsUseCase;
    }

    @Operation(summary = "받은 수정 요청", description = "끝나지 않은 요청만." + NOT_FOUND)
    @GetMapping
    public EventCorrectionsResponse open(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return EventCorrectionsResponse.from(eventCorrectionsUseCase.open(actingStaff, eventId));
    }

    @Operation(summary = "수정 완료", description = "관리자의 처리 목록에 확인할 일로 올라간다. 이미 알렸거나 끝난 요청이면 409 CORRECTION_NOT_AWAITED, 그 행사의 요청이 "
            + "아니면 404 CORRECTION_NOT_FOUND." + NOT_FOUND + " 운영진 조작 기록에 남는다.")
    @PostMapping("/{correctionId}/fix")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fix(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long correctionId) {
        eventCorrectionsUseCase.fix(actingStaff, eventId, correctionId);
    }
}
