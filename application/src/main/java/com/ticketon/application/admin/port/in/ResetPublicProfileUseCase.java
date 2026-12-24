package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;

/** 부적절한 공개 정보를 관리자가 초기화한다(docs/01 "수집 정보", "공개 페이지"). 메일로 알리고 조작 기록에 남긴다. */
public interface ResetPublicProfileUseCase {

    /** 로고를 지운다. 닫힌 주최자도 된다 — 페이지가 남아 있다. */
    void resetLogo(AccountRef admin, long organizerId);

    /** 닉네임을 랜덤 닉네임으로 바꾼다. */
    void resetNickname(AccountRef admin, long staffAccountId);

    /** 한 줄 소개를 비운다. */
    void resetIntroduction(AccountRef admin, long staffAccountId);
}
