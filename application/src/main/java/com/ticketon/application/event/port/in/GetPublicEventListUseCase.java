package com.ticketon.application.event.port.in;

/** 공개 행사 목록 — 로그인하지 않은 사람도 본다. */
public interface GetPublicEventListUseCase {

    PublicEventListResult get(GetPublicEventListQuery query);
}
