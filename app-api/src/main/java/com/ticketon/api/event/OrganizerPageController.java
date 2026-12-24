package com.ticketon.api.event;

import com.ticketon.application.event.port.in.GetOrganizerPageUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 주최자 페이지(docs/01 "공개 페이지 — 주최자 페이지"). */
@RestController
@Tag(name = "주최자 페이지", description = "소개 · 운영진 · 진행 중 · 지난 행사 (docs/01)")
public class OrganizerPageController {

    private final GetOrganizerPageUseCase getOrganizerPageUseCase;

    public OrganizerPageController(GetOrganizerPageUseCase getOrganizerPageUseCase) {
        this.getOrganizerPageUseCase = getOrganizerPageUseCase;
    }

    @Operation(summary = "주최자 페이지", description = "로그인 없이 누구나 본다. 공개 행사만 나오고 작성 중 · 삭제 · 전부 취소된 행사는 빠진다. 닫힌 주최자는 "
            + "closed가 true로 남는다. 없거나 승인 전이거나 영구 정지된 주최자면 404 ORGANIZER_NOT_FOUND.")
    @GetMapping("/api/public/organizers/{organizerId}")
    public OrganizerPageResponse get(@PathVariable long organizerId) {
        return OrganizerPageResponse.from(getOrganizerPageUseCase.get(organizerId));
    }
}
