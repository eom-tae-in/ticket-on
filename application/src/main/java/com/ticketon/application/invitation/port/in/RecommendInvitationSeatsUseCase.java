package com.ticketon.application.invitation.port.in;

import com.ticketon.domain.invitation.AdjacentSeats;
import java.util.Optional;

/** 단체 초대의 연석 추천(docs/09 "연석 자동 추천 규칙"). 운영진 누구나 본다. */
public interface RecommendInvitationSeatsUseCase {

    /**
     * @return 두 열로 나눠도 붙은 자리가 없으면 비어 있다 — 주최자가 직접 고른다
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니거나 주최자가 활동 중이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사, 행사에 없는 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    끝났거나 취소된 회차면
     */
    Optional<AdjacentSeats> recommend(RecommendInvitationSeatsQuery query);
}
