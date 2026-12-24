package com.ticketon.application.event.port.in;

/** 주최자 페이지 — 누구나 로그인 없이 본다(docs/01 "공개 페이지 — 주최자 페이지"). */
public interface GetOrganizerPageUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없거나, 승인 전이거나, 영구 정지된 주최자면 */
    OrganizerPageResult get(long organizerId);
}
