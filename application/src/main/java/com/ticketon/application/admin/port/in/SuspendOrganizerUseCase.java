package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;

/**
 * 주최자 정지와 해제(docs/01 "정지 4단계"). 정지는 주최자에 걸리고 판매 중단과 취소는 고른 행사에만 한다. 사유를 운영진에게 메일로 보내고, 고른 행사의
 * 기다리는 신고를 "조치했습니다"로 닫는다.
 */
public interface SuspendOrganizerUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없는 주최자면 */
    OrganizerSuspensionResult get(AccountRef admin, long organizerId);

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 영구 정지인데 최고 관리자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 주최자면
     * @throws com.ticketon.domain.error.RuleViolationException    활동 중이 아니거나, 지금보다 낮은 단계거나, 대상 행사가 맞지 않거나, 3 · 4단계인데
     *                                                             적은 주최자명이 다르면
     */
    void suspend(SuspendOrganizerCommand command);

    /**
     * 판매는 저절로 열리지 않는다. 이미 나간 환불은 되돌리지 않는다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 정지 중이 아니거나 영구 정지면
     */
    void lift(AccountRef admin, long organizerId);
}
