package com.ticketon.api.organizer;

import com.ticketon.api.security.CurrentStaff;
import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.application.settlement.port.in.CloseOrganizerUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 주최자 닫기 — 소유자만(docs/01 "탈퇴와 주최자 닫기"). */
@RestController
@RequestMapping("/api/organizer/organizers/{organizerId}/closing")
@Tag(name = "주최자 닫기", description = "주최자 닫기 — 소유자만, 정산이 끝나지 않은 행사와 미수금이 없을 때 (docs/01 \"탈퇴와 주최자 닫기\")")
public class OrganizerClosingController {

    private final CloseOrganizerUseCase closeOrganizerUseCase;

    public OrganizerClosingController(CloseOrganizerUseCase closeOrganizerUseCase) {
        this.closeOrganizerUseCase = closeOrganizerUseCase;
    }

    @Operation(summary = "닫을 수 있는지 보기", description = "정산이 끝나지 않은 행사와 미수금을 돌려준다. 운영자면 403 OWNER_ONLY_ACTION, 지금 "
            + "운영진이 아니면 403 NOT_ORGANIZER_STAFF, 활동 중인 주최자가 아니면 403 ORGANIZER_NOT_ACTIVE.")
    @GetMapping
    public OrganizerClosingResponse closing(@CurrentStaff ActingStaff actingStaff) {
        return OrganizerClosingResponse.from(closeOrganizerUseCase.getClosing(actingStaff));
    }

    @Operation(summary = "닫기", description = "주최자를 닫는다. 운영진 전원의 소속이 끝나고 운영자에게 메일이 간다. 주최자 페이지와 지난 행사 페이지는 "
            + "남는다. 다시 열려면 신청해 심사를 받는다. 정산이 끝나지 않은 행사가 있으면 409 ORGANIZER_HAS_UNSETTLED_EVENT, 미수금이 있으면 409 "
            + "ORGANIZER_HAS_RECEIVABLE. 403은 조회와 같다.")
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@CurrentStaff ActingStaff actingStaff) {
        closeOrganizerUseCase.close(actingStaff);
    }
}
