package com.ticketon.application.eventchange.port.in;

/**
 * 불가항력으로 보류한 배상을 정한다 — 들어오는 포트. 관리자 쪽(불가항력 확인)이 권한을 확인하고 자기 트랜잭션 안에서 부른다(docs/04 "불가항력이면
 * 배상이 없습니다").
 */
public interface DecideHeldCompensationUseCase {

    /**
     * 배상하면 예매 건마다 결제 · 환불 내역에 배상 한 줄을 남긴다. 결과는 저장한 뒤 관객과 주최자에게 이메일로 이어서 나간다.
     *
     * @throws com.ticketon.domain.error.NotFoundException      없는 취소 이력이면
     * @throws com.ticketon.domain.error.RuleViolationException 기다리는 배상이 없으면
     */
    HeldCompensationDecisionResult decide(DecideHeldCompensationCommand command);
}
