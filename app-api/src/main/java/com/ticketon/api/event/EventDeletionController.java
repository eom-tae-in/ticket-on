package com.ticketon.api.event;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.event.port.in.DeleteEventCommand;
import com.ticketon.application.event.port.in.DeleteEventUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 행사 삭제(docs/04 "행사 삭제", docs/13 "설정"). 지울 수 있는지와 누가 지우는지는 유스케이스가 본다. */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}")
@Tag(name = "행사 삭제", description = "표가 팔리거나 초대권이 나간 적이 없는 행사를 지운다 (docs/04 \"행사 삭제\")")
public class EventDeletionController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final DeleteEventUseCase deleteEventUseCase;

    public EventDeletionController(DeleteEventUseCase deleteEventUseCase) {
        this.deleteEventUseCase = deleteEventUseCase;
    }

    @Operation(summary = "행사 삭제", description = "행사를 지우고 204를 준다. 내 행사 목록, 공개 목록, 주최자 페이지에서 사라지고, 공유된 행사 링크는 "
            + "404 EVENT_DELETED(\"삭제된 행사입니다\")를 준다. 작성 중 행사는 운영진 누구나, 판매를 시작한 행사는 소유자만 지운다(아니면 403 "
            + "OWNER_ONLY_ACTION). 결제된 예매나 초대권이 한 번이라도 있었으면 모두 취소 · 회수됐어도 409 EVENT_HAD_TICKETS, 지금 자리를 "
            + "잡고 결제하는 관객이 있으면 409 EVENT_BEING_BOOKED. 그 주최자의 운영진이 아니면 403 NOT_ORGANIZER_STAFF, 활동 중인 주최자가 "
            + "아니면 403 ORGANIZER_NOT_ACTIVE, 없거나 이미 지운 행사 · 다른 주최자의 행사면 404 EVENT_NOT_FOUND. 운영진 조작 기록에 남는다.")
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@CurrentStaff ActingStaff actingStaff, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        deleteEventUseCase.delete(new DeleteEventCommand(actingStaff, eventId));
    }
}
