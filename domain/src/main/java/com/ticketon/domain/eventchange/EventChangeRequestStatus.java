package com.ticketon.domain.eventchange;

/** 변경 신청의 상태. */
public enum EventChangeRequestStatus {

    /** 관리자의 승인을 기다린다. */
    REQUESTED,

    APPROVED,

    REJECTED,

    /** 주최자가 거뒀거나, 기다리는 사이 그 회차가 취소됐다. */
    WITHDRAWN
}
