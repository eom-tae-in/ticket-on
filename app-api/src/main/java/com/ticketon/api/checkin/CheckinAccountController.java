package com.ticketon.api.checkin;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.checkin.port.in.GetCheckinAccountUseCase;
import com.ticketon.application.checkin.port.in.IssueCheckinAccountUseCase;
import com.ticketon.application.checkin.port.in.ReissueCheckinPasswordCommand;
import com.ticketon.application.checkin.port.in.ReissueCheckinPasswordUseCase;
import com.ticketon.application.organizer.port.in.ActingStaff;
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

@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/events/{eventId}/checkin-account")
@Tag(name = "검표 계정", description = "행사의 검표 계정 만들기 · 비밀번호 재발급 — 운영진 누구나, 행사가 끝날 때까지 (docs/01 \"검표 계정\")")
public class CheckinAccountController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final GetCheckinAccountUseCase getCheckinAccountUseCase;
    private final IssueCheckinAccountUseCase issueCheckinAccountUseCase;
    private final ReissueCheckinPasswordUseCase reissueCheckinPasswordUseCase;

    public CheckinAccountController(GetCheckinAccountUseCase getCheckinAccountUseCase, IssueCheckinAccountUseCase issueCheckinAccountUseCase,
            ReissueCheckinPasswordUseCase reissueCheckinPasswordUseCase) {
        this.getCheckinAccountUseCase = getCheckinAccountUseCase;
        this.issueCheckinAccountUseCase = issueCheckinAccountUseCase;
        this.reissueCheckinPasswordUseCase = reissueCheckinPasswordUseCase;
    }

    @Operation(summary = "검표 계정 보기", description = "검표 아이디. 비밀번호는 만들 때와 재발급할 때만 보인다.")
    @GetMapping
    public CheckinAccountResponse get(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return CheckinAccountResponse.from(getCheckinAccountUseCase.get(actingStaff, eventId));
    }

    @Operation(summary = "검표 계정 만들기", description = "아이디와 비밀번호를 만들어 201로 돌려준다. 이미 있으면 409 CHECKIN_ACCOUNT_ALREADY_ISSUED, "
            + "지난 행사면 409 EDIT_LOCKED_FOR_PAST_EVENT. 운영진 조작 기록에 남는다.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public IssuedCheckinAccountResponse issue(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId) {
        return IssuedCheckinAccountResponse.from(issueCheckinAccountUseCase.issue(actingStaff, eventId));
    }

    @Operation(summary = "비밀번호 재발급", description = "새 비밀번호를 돌려주고 로그인된 기기를 모두 끊는다. 오늘 회차가 있는데 disconnectConfirmed가 "
            + "false면 409 CHECKIN_DISCONNECT_NOT_CONFIRMED, 지난 행사면 409 EDIT_LOCKED_FOR_PAST_EVENT. 운영진 조작 기록에 남는다.")
    @PostMapping("/password-reissue")
    public IssuedCheckinAccountResponse reissue(@CurrentStaff ActingStaff actingStaff,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long eventId, @Valid @RequestBody ReissueCheckinPasswordRequest request) {
        return IssuedCheckinAccountResponse.from(reissueCheckinPasswordUseCase.reissue(
                new ReissueCheckinPasswordCommand(actingStaff, eventId, request.disconnectConfirmed())));
    }
}
