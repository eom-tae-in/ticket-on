package com.ticketon.api.event;

import com.ticketon.application.booking.port.in.GetPublicEventQuery;
import com.ticketon.application.booking.port.in.GetPublicEventUseCase;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 관리자가 보는 행사 페이지. 공개 주소는 관객 세션으로 열리므로 관리자 영역의 주소를 따로 둔다. */
@RestController
@RequestMapping("/api/admin/event-pages/{publicAddress}")
@Tag(name = "관리자가 보는 행사 페이지", description = "작성 중 · 비공개 · 내린 행사도 미리보기로 열린다 (docs/03 \"공개 범위\")")
public class AdminEventPreviewController {

    private final GetPublicEventUseCase getPublicEventUseCase;

    public AdminEventPreviewController(GetPublicEventUseCase getPublicEventUseCase) {
        this.getPublicEventUseCase = getPublicEventUseCase;
    }

    @Operation(summary = "행사 페이지 미리보기", description = "암호를 묻지 않고, 응답의 preview는 늘 true다. 없으면 404 EVENT_NOT_FOUND, 지운 행사면 404 "
            + "EVENT_DELETED.")
    @GetMapping
    public PublicEventResponse get(@PathVariable String publicAddress) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        return PublicEventResponse.from(getPublicEventUseCase.get(GetPublicEventQuery.byAdmin(new EventPublicAddress(publicAddress))));
    }
}
