package com.ticketon.application.admin.port.in;

/**
 * 불가항력 확인 — 들어오는 포트. 인정하면 보류한 배상을 면제하고, 아니면 지급한다. 두 등급의 관리자가 모두 한다(docs/01 "관리자 2등급").
 */
public interface DecideForceMajeureUseCase {

    /**
     * @throws com.ticketon.domain.error.NotFoundException      없는 취소면
     * @throws com.ticketon.domain.error.RuleViolationException 이미 정했거나 보류한 배상이 없으면
     */
    void decide(DecideForceMajeureCommand command);
}
