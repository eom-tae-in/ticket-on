package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.ForceMajeureReview;

/** 불가항력 확인 화면 — 들어오는 포트. 이미 정한 것도 결과와 함께 본다. */
public interface GetForceMajeureReviewUseCase {

    /** @throws com.ticketon.domain.error.NotFoundException 없거나 보류한 배상이 없던 취소면 */
    ForceMajeureReview get(GetForceMajeureReviewQuery query);
}
