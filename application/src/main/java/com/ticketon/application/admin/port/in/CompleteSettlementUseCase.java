package com.ticketon.application.admin.port.in;

/** 정산 완료 처리(docs/11 "정산 완료 처리는 관리자가 수동으로"). */
public interface CompleteSettlementUseCase {

    /**
     * 정산을 마치고 행사를 '정산 완료'로 바꾼다. 마이너스면 미수금을 남긴다. 결과는 주최자에게 메일로 간다.
     *
     * @throws com.ticketon.domain.error.NotFoundException      없는 행사면
     * @throws com.ticketon.domain.error.RuleViolationException 끝나지 않았거나, 이미 마쳤거나, 불가항력 확인이 남았거나, 본 뒤에 금액 · 계좌가
     *                                                          바뀌었으면
     */
    void complete(CompleteSettlementCommand command);
}
