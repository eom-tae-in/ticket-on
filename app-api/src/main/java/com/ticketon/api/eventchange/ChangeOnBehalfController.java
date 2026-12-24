package com.ticketon.api.eventchange;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.HandleChangeOnBehalfUseCase;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.SessionPerformers;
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

/**
 * 공연 지연과 출연자 변경을 관리자가 대신 처리한다. 화면이 주최자의 처리와 같아 요청과 응답을 함께 쓴다({@link PerformanceDelayController},
 * {@link PerformerChangeController}).
 */
@RestController
@RequestMapping("/api/admin/events/{eventId}/sessions/{sessionId}")
@Tag(name = "대신 처리", description = "주최자가 하지 않은 공연 지연 처리와 출연자 변경 알림 — 관리자 (docs/01 \"신고\")")
public class ChangeOnBehalfController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private static final String SAME_AS_ORGANIZER = " 거절은 주최자가 할 때와 같다. 운영진에게 메일을 보내고 기다리는 신고를 닫는다.";

    private final HandleChangeOnBehalfUseCase handleChangeOnBehalfUseCase;

    public ChangeOnBehalfController(HandleChangeOnBehalfUseCase handleChangeOnBehalfUseCase) {
        this.handleChangeOnBehalfUseCase = handleChangeOnBehalfUseCase;
    }

    @Operation(summary = "공연 지연 확인", description = "언제부터 시작했어야 처리하는지와 입장한 티켓에 돌려줄 금액.")
    @GetMapping("/delay")
    public DelayImpactResponse previewDelay(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return DelayImpactResponse.from(handleChangeOnBehalfUseCase.previewDelay(account, eventId, sessionId));
    }

    @Operation(summary = "공연 지연 대신 처리", description = "입장한 티켓마다 10%를 돌려준다." + SAME_AS_ORGANIZER)
    @PostMapping("/delay")
    public DelayRefundResponse handleDelay(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody HandlePerformanceDelayRequest request) {
        return DelayRefundResponse.from(handleChangeOnBehalfUseCase.handleDelay(account, eventId, sessionId, request.actualStart().toInstant()));
    }

    @Operation(summary = "출연자 변경 확인", description = "그 회차의 지금 출연과 알림을 받을 사람 수.")
    @GetMapping("/performer-change")
    public PerformerChangePreviewResponse previewPerformerChange(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId) {
        return PerformerChangePreviewResponse.from(handleChangeOnBehalfUseCase.previewPerformerChange(account, eventId, sessionId));
    }

    @Operation(summary = "출연자 변경 대신 알리기", description = "이미 산 표에 공제 없는 취소와 10% 배상이 붙는다." + SAME_AS_ORGANIZER)
    @PostMapping("/performer-change")
    public PerformerChangeAnnouncedResponse announcePerformerChange(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long sessionId, @Valid @RequestBody AnnouncePerformerChangeRequest request) {
        return PerformerChangeAnnouncedResponse.from(handleChangeOnBehalfUseCase.announcePerformerChange(account, eventId, sessionId,
                request.description(), SessionPerformers.fromInput(request.performers())));
    }
}
