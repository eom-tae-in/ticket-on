package com.ticketon.application.booking.port.in;

/** 행사 상세 — 로그인하지 않은 사람도 본다(docs/13 "1. 공개 영역"). 회차 · 구역마다의 가격과 잔여는 회차 선택 화면도 쓴다. */
public interface GetPublicEventUseCase {

    /**
     * @throws com.ticketon.domain.error.NotFoundException         없거나 작성 중이면(EVENT_NOT_FOUND), 지웠으면(EVENT_DELETED)
     * @throws com.ticketon.domain.error.PermissionDeniedException 암호 보호 행사를 암호 없이 열면(EVENT_PASSWORD_NEEDED)
     */
    PublicEventResult get(GetPublicEventQuery query);
}
