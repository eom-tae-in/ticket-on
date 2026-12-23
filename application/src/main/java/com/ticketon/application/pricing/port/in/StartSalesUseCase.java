package com.ticketon.application.pricing.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 판매 시작(위저드 7단계) — 들어오는 포트. 빠진 것이 없으면 작성 중에서 판매 대기로 넘기고(오픈 시각이 비었거나 지났으면 바로 판매 중), 변경 이력의 첫
 * 버전과 조작 기록을 남긴다(docs/03 "행사 만들기 위저드", docs/04 "전환 트리거"). 빠진 것이 있으면 아무것도 바꾸지 않고 목록을 돌려준다. 운영진 누구나
 * 한다.
 */
public interface StartSalesUseCase {

    /**
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE})
     * @throws NotFoundException         없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     * @throws RuleViolationException    이미 판매를 시작한 행사면({@link EventErrorCode#SALES_ALREADY_STARTED})
     */
    StartSalesResult start(StartSalesCommand command);
}
