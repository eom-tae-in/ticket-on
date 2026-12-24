package com.ticketon.application.admin.port.in;

import com.ticketon.application.eventchange.port.in.EventChangeReviewResult;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.organizer.RejectionReason;

/** 연기 · 장소 변경 승인 — 들어오는 포트. 두 등급의 관리자가 모두 하고 조작 기록에 남는다. */
public interface ReviewEventChangeUseCase {

    /**
     * 승인 화면 — 이미 처리한 신청도 결과와 함께 본다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 없는 신청이면
     */
    EventChangeReviewResult get(AccountRef admin, long requestId);

    /**
     * @throws com.ticketon.domain.error.NotFoundException      없는 신청이면
     * @throws com.ticketon.domain.error.RuleViolationException 이미 처리했으면, 그사이 옮길 수 없게 됐으면
     */
    void approve(AccountRef admin, long requestId);

    /**
     * @throws com.ticketon.domain.error.NotFoundException      없는 신청이면
     * @throws com.ticketon.domain.error.RuleViolationException 이미 처리했으면
     */
    void reject(AccountRef admin, long requestId, RejectionReason reason);
}
