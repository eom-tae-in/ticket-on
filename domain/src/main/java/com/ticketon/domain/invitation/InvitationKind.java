package com.ticketon.domain.invitation;

/**
 * 초대권 종류 — 관계가 아니라 <b>행동</b>을 묻는다(docs/09 "왜 '지인 / 비즈니스'가 아닌가"). 각자에게 보내면 개별, 한 명에게 몰아주면 단체다.
 */
public enum InvitationKind {

    /** 개별 초대 — 받는 사람마다 초대권 하나, 티켓 한 장, 링크 하나. */
    INDIVIDUAL,

    /** 단체 초대 — 대표자 · 단체명 하나에 티켓 여러 장. 담당자가 링크 하나를 받아 나눈다. */
    GROUP
}
