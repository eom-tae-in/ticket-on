package com.ticketon.api.admin;

import com.ticketon.api.security.CurrentAccount;
import com.ticketon.application.admin.port.in.ProvideOrganizerInformationUseCase;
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

/** 비사업자 주최자 정보 제공. 등록 · 제공 · 거절은 조작 기록에 남는다. */
@RestController
@RequestMapping("/api/admin")
@Tag(name = "주최자 정보 제공", description = "분쟁이 있는 예매자에게 근거가 있을 때만 준다 (docs/01 \"판매자 정보\")")
public class OrganizerInformationController {

    private static final String INVALID_ID_MESSAGE = "형식이 올바르지 않습니다.";

    private final ProvideOrganizerInformationUseCase provideOrganizerInformationUseCase;

    public OrganizerInformationController(ProvideOrganizerInformationUseCase provideOrganizerInformationUseCase) {
        this.provideOrganizerInformationUseCase = provideOrganizerInformationUseCase;
    }

    @Operation(summary = "정보 제공 요청 등록", description = "공문이나 메일을 보고 등록하면 처리 목록에 들어간다. 사업자 주최자면 409 "
            + "ORGANIZER_INFORMATION_ALREADY_PUBLIC, 관객이 탈퇴했으면 409 INFORMATION_RECIPIENT_WITHDRAWN.")
    @PostMapping("/bookings/{bookingId}/organizer-information-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterInformationRequestResponse register(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long bookingId, @Valid @RequestBody RegisterInformationRequestRequest request) {
        return new RegisterInformationRequestResponse(provideOrganizerInformationUseCase.register(account, bookingId, request.requester(),
                request.caseNumber()));
    }

    @Operation(summary = "정보 제공 요청 처리 화면", description = "없으면 404 INFORMATION_REQUEST_NOT_FOUND.")
    @GetMapping("/organizer-information-requests/{requestId}")
    public OrganizerInformationReviewResponse review(@CurrentAccount AccountRef account,
            @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId) {
        return OrganizerInformationReviewResponse.from(provideOrganizerInformationUseCase.review(account, requestId));
    }

    @Operation(summary = "정보 제공", description = "관객에게 메일로 보내고 근거를 기록한다. 이미 처리했으면 409 INFORMATION_REQUEST_ALREADY_CLOSED.")
    @PostMapping("/organizer-information-requests/{requestId}/provision")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void provide(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId,
            @Valid @RequestBody ProvideOrganizerInformationRequest request) {
        provideOrganizerInformationUseCase.provide(account, requestId, request.ground().toGround());
    }

    @Operation(summary = "정보 제공 거절", description = "까닭을 기록한다. 이미 처리했으면 409 INFORMATION_REQUEST_ALREADY_CLOSED.")
    @PostMapping("/organizer-information-requests/{requestId}/rejection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reject(@CurrentAccount AccountRef account, @PathVariable @Positive(message = INVALID_ID_MESSAGE) long requestId,
            @Valid @RequestBody AdminActionReasonRequest request) {
        provideOrganizerInformationUseCase.reject(account, requestId, request.reason());
    }
}
