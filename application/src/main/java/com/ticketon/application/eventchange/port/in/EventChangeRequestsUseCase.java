package com.ticketon.application.eventchange.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.List;

/** 승인을 기다리는 연기 · 장소 변경 — 운영진 누구나 보고 거둔다. */
public interface EventChangeRequestsUseCase {

    /** 신청한 순서대로. */
    List<PendingEventChangeResult> pending(ActingStaff actingStaff, long eventId);

    /**
     * 신청을 거둔다.
     *
     * @throws com.ticketon.domain.error.NotFoundException      그 행사의 신청이 아니면
     * @throws com.ticketon.domain.error.RuleViolationException 이미 처리했거나 거뒀으면
     */
    void withdraw(ActingStaff actingStaff, long eventId, long requestId);
}
