package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.ForceMajeureReview;
import java.util.Optional;

/** 불가항력 확인 화면 조회 — 나가는 포트. */
public interface ForceMajeureReviewQueryPort {

    /** @return 불가항력으로 보류한 배상이 없던 취소면 비어 있다 */
    Optional<ForceMajeureReview> find(long cancellationId);
}
