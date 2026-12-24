package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ManageAudienceUseCase;
import com.ticketon.domain.account.AccountRef;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 사용자 찾기와 이용 정지. 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin/audiences")
@Tag(name = "사용자 찾기", description = "관객을 찾아 이용을 정지하고 푼다 (docs/01 \"관객 이용 정지\")")
public class AudienceManagementController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final ManageAudienceUseCase manageAudienceUseCase;

    public AudienceManagementController(ManageAudienceUseCase manageAudienceUseCase) {
        this.manageAudienceUseCase = manageAudienceUseCase;
    }

    @Operation(summary = "사용자 찾기", description = "이메일이나 전화번호 전체가 같은 관객을 찾는다. 없으면 404 AUDIENCE_NOT_FOUND.")
    @PostMapping("/search")
    public FoundAudienceResponse find(@CurrentAccount AccountRef account, @Valid @RequestBody AdminSearchRequest request) {
        return FoundAudienceResponse.from(manageAudienceUseCase.find(account, request.keyword()));
    }

    @Operation(summary = "이용 정지", description = "새 예매 · 변경 · 신고를 막고 사유를 메일로 보낸다. 로그인과 이미 산 표는 그대로다. 이미 정지했으면 "
            + "409 AUDIENCE_ALREADY_SUSPENDED, 이메일 인증 전이면 409 AUDIENCE_NOT_ACTIVE.")
    @PostMapping("/{audienceAccountId}/suspension")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void suspend(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long audienceAccountId,
            @Valid @RequestBody AdminActionReasonRequest request) {
        manageAudienceUseCase.suspend(account, audienceAccountId, request.reason());
    }

    @Operation(summary = "이용 정지 해제", description = "정지 중이 아니면 409 AUDIENCE_NOT_SUSPENDED.")
    @PostMapping("/{audienceAccountId}/suspension/lift")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lift(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long audienceAccountId) {
        manageAudienceUseCase.lift(account, audienceAccountId);
    }
}
