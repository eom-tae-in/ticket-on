package com.ticketon.application.admin.query;

/** 관리자 주최자 목록에서 고르는 묶음. 심사 중인 주최자는 처리 목록에서 보므로 어디에도 들지 않는다. */
public enum OrganizerDirectoryFilter {

    /** 모두. */
    ALL,

    /** 활동 중이고 정지되지 않은 주최자. */
    ACTIVE,

    /** 정지 1~4단계가 걸린 주최자. */
    SUSPENDED,

    /** 스스로 닫은 주최자. */
    CLOSED,

    /** 받지 못한 미수금이 있는 주최자. */
    WITH_RECEIVABLE
}
