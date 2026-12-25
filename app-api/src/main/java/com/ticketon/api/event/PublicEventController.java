package com.ticketon.api.event;

import com.ticketon.application.booking.port.in.GetPublicEventQuery;
import com.ticketon.application.booking.port.in.GetPublicEventUseCase;
import com.ticketon.application.event.port.in.UnlockEventCommand;
import com.ticketon.application.event.port.in.UnlockEventUseCase;
import com.ticketon.domain.account.ClientAddress;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventPassword;
import com.ticketon.domain.event.EventPreviewToken;
import com.ticketon.domain.event.EventPublicAddress;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 행사 상세 — 로그인 없이 누구나 연다(docs/13 "1. 공개 영역"). 회차 선택 화면도 이 응답을 쓴다. */
@RestController
@RequestMapping("/api/public/events/{publicAddress}")
@Tag(name = "공개 — 행사 찾기")
public class PublicEventController {

    private final GetPublicEventUseCase getPublicEventUseCase;
    private final UnlockEventUseCase unlockEventUseCase;

    public PublicEventController(GetPublicEventUseCase getPublicEventUseCase, UnlockEventUseCase unlockEventUseCase) {
        this.getPublicEventUseCase = getPublicEventUseCase;
        this.unlockEventUseCase = unlockEventUseCase;
    }

    @Operation(summary = "행사 상세", description = "소개 · 회차 · 가격 · 잔여 · 취소 규정 · 판매자 정보. 끝났거나 취소된 행사는 가격과 잔여 없이 남는다. 링크 전용 "
            + "행사는 주소를 알면 열린다. 없거나 작성 중이면 404 EVENT_NOT_FOUND, 지운 행사면 404 EVENT_DELETED(\"삭제된 행사입니다\"), 암호 보호 행사를 암호 "
            + "없이 열면 403 EVENT_PASSWORD_NEEDED — 암호를 받아 /unlock을 부른다. 미리보기 링크의 열쇠(preview)가 맞으면 작성 중이거나 암호가 걸린 행사도 "
            + "열리고 응답의 preview가 true다. 예매는 되지 않는다.")
    @GetMapping
    public PublicEventResponse get(@PathVariable String publicAddress,
            @Parameter(description = "미리보기 링크의 열쇠") @RequestParam(required = false) String preview, HttpServletRequest request) {
        EventPublicAddress address = addressOf(publicAddress);
        return PublicEventResponse.from(getPublicEventUseCase.get(new GetPublicEventQuery(address, EventViewingPasses.find(request, address),
                previewTokenOf(preview), false)));
    }

    @Operation(summary = "암호 보호 행사 열기", description = "암호가 맞으면 이 브라우저의 세션에서 그 행사가 열린다. 로그인해도 이어지고, 주최자가 암호를 바꾸면 다시 "
            + "묻는다. 틀리면 409 EVENT_PASSWORD_MISMATCH, 10번 연속 틀리면 15분 동안 409 EVENT_PASSWORD_TEMPORARILY_BLOCKED.")
    @PostMapping("/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlock(@PathVariable String publicAddress, @Valid @RequestBody UnlockEventRequest body, HttpServletRequest request) {
        EventPublicAddress address = addressOf(publicAddress);
        unlockEventUseCase.unlock(new UnlockEventCommand(address, new EventPassword(body.password()),
                        ClientAddress.of(request.getRemoteAddr())))
                .ifPresent(pass -> EventViewingPasses.add(request, address, pass));
    }

    private static EventPublicAddress addressOf(String publicAddress) {
        if (!EventPublicAddress.isValid(publicAddress)) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소의 꼴이 아님");
        }
        return new EventPublicAddress(publicAddress);
    }

    /** 꼴이 틀린 열쇠는 없는 것과 같다 — 미리보기가 아닌 것으로 연다. */
    private static EventPreviewToken previewTokenOf(String preview) {
        return EventPreviewToken.isValid(preview) ? new EventPreviewToken(preview) : null;
    }
}
