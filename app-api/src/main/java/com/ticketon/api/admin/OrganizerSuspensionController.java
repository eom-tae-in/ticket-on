package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.SuspendOrganizerUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 주최자 정지 4단계와 해제. 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/organizers/{organizerId}/suspension")
@Tag(name = "주최자 정지", description = "정지는 주최자에, 판매 중단과 취소는 고른 행사에 (docs/01 \"정지 4단계\")")
public class OrganizerSuspensionController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final SuspendOrganizerUseCase suspendOrganizerUseCase;

    public OrganizerSuspensionController(SuspendOrganizerUseCase suspendOrganizerUseCase) {
        this.suspendOrganizerUseCase = suspendOrganizerUseCase;
    }

    @Operation(summary = "정지 화면", description = "지금까지의 정지와 고를 수 있는 행사. 없는 주최자면 404 ORGANIZER_NOT_FOUND.")
    @GetMapping
    public OrganizerSuspensionResponse get(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long organizerId) {
        return OrganizerSuspensionResponse.from(suspendOrganizerUseCase.get(account, organizerId));
    }

    @Operation(summary = "정지", description = "사유를 운영진에게 메일로 보낸다. 3 · 4단계는 되돌릴 수 없어 주최자명을 적어야 하고, 다르면 409 "
            + "ORGANIZER_NAME_MISMATCH. 지금보다 낮은 단계면 409 SUSPENSION_STAGE_LOWER, 2 · 3단계인데 대상 행사가 없거나 맞지 않으면 409 "
            + "SUSPENSION_EVENT_INVALID, 활동 중이 아니면 409 ORGANIZER_NOT_ACTIVE. 4단계는 최고 관리자만 한다.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspend(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long organizerId,
            @Valid @RequestBody SuspendOrganizerRequest request) {
        suspendOrganizerUseCase.suspend(request.toCommand(account, organizerId));
    }

    @Operation(summary = "해제", description = "판매는 저절로 열리지 않고 주최자가 재개한다. 정지 중이 아니면 409 ORGANIZER_NOT_SUSPENDED, 영구 정지면 409 "
            + "PERMANENT_SUSPENSION_NOT_LIFTABLE.")
    @PostMapping("/lift")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lift(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long organizerId) {
        suspendOrganizerUseCase.lift(account, organizerId);
    }
}
