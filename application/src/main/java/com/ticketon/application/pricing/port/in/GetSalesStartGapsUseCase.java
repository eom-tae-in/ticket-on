package com.ticketon.application.pricing.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import java.util.List;

/**
 * 판매 시작 전 검토(위저드 7단계를 열 때) — 들어오는 포트. [판매 시작]을 누르기 전에 빠진 것을 미리 보여 준다. 운영진 누구나 본다. 보기만 하므로 조작
 * 기록을 남기지 않는다.
 */
public interface GetSalesStartGapsUseCase {

    /**
     * @return 빠진 것, 위저드 단계 순서. 비어 있으면 판매를 시작할 수 있다
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE})
     * @throws NotFoundException         없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     */
    List<SalesStartGapResult> get(GetSalesStartGapsQuery query);
}
