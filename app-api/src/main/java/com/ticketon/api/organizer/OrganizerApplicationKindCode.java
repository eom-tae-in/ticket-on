package com.ticketon.api.organizer;

import com.ticketon.domain.organizer.OrganizerApplicationKind;

/** 주최자 신청 종류의 API 이름 — 새 신청이거나 닫힌 주최자를 다시 여는 신청이다. */
public enum OrganizerApplicationKindCode {

    NEW,
    REOPENING;

    public static OrganizerApplicationKindCode from(OrganizerApplicationKind kind) {
        return switch (kind) {
            case NEW -> NEW;
            case REOPENING -> REOPENING;
        };
    }
}
