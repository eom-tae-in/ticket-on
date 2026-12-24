package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import java.util.List;

/** 관리자 — 정산 완료 처리 화면(docs/13 "정산 완료 처리"). */
public interface GetSettlementsUseCase {

    /** 정산을 기다리는 행사 전부, 기한이 가까운 순. */
    List<SettlementToCompleteResult> list(AccountRef admin);

    /**
     * 한 행사의 확인 화면. 이미 마친 정산도 그때의 금액과 계좌로 준다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 없거나 아직 끝나지 않은 행사면
     */
    SettlementReviewResult get(AccountRef admin, long eventId);
}
