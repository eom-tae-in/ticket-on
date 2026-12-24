package com.ticketon.api.invitation;

import com.ticketon.application.invitation.port.in.GetInvitationPageUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 초대권 링크 페이지(docs/09 "링크 구조") — 로그인 없이 연다. */
@RestController
@Tag(name = "초대권")
public class InvitationPageController {

    private final GetInvitationPageUseCase getInvitationPageUseCase;

    public InvitationPageController(GetInvitationPageUseCase getInvitationPageUseCase) {
        this.getInvitationPageUseCase = getInvitationPageUseCase;
    }

    @Operation(summary = "초대권 링크 열기", description = "로그인이 필요 없다. 단체면 티켓 전부, 개별이면 그 한 장이다. 모두 회수했거나 행사가 끝났으면 "
            + "200에 까닭(invalid)을 담는다. 아무 초대권도 가리키지 않으면 404 INVITATION_NOT_FOUND.")
    @GetMapping("/api/public/invitations/{linkKey}")
    public InvitationPageResponse open(@PathVariable String linkKey) {
        return InvitationPageResponse.from(getInvitationPageUseCase.get(linkKey));
    }
}
