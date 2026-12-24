package com.ticketon.domain.organizer;

/** 주최자 신청의 종류(docs/01 "닫힌 주최자를 다시 열 때"). */
public enum OrganizerApplicationKind {

    /** 새 주최자 신청 — 심사받는 주최자가 심사 중이다. */
    NEW,

    /** 닫힌 주최자를 다시 여는 신청 — 승인하면 그 주최자의 이력이 이어진다. */
    REOPENING
}
