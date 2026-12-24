package com.ticketon.api.invitation;

import com.ticketon.domain.invitation.InvitationKind;

/** 초대권 종류의 API 이름. */
public enum InvitationKindCode {

    /** 개별 — 받는 사람마다 한 장, 링크도 하나씩. */
    INDIVIDUAL,

    /** 단체 — 대표자 하나에게 여러 장, 링크 하나. */
    GROUP;

    InvitationKind toKind() {
        return switch (this) {
            case INDIVIDUAL -> InvitationKind.INDIVIDUAL;
            case GROUP -> InvitationKind.GROUP;
        };
    }

    static InvitationKindCode from(InvitationKind kind) {
        return switch (kind) {
            case INDIVIDUAL -> INDIVIDUAL;
            case GROUP -> GROUP;
        };
    }
}
