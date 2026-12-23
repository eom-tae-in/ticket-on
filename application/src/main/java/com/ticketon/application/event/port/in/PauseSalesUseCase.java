package com.ticketon.application.event.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 판매 중단 — 들어오는 포트. 신규 예매만 멈추고 기존 예매는 그대로이며, 행사를 목록에서 숨기지 않는다(docs/04 "판매 중단"). 운영진 누구나 하고 조작 기록에
 * 남는다.
 */
public interface PauseSalesUseCase {

    /**
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE})
     * @throws NotFoundException         없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     * @throws RuleViolationException    이미 판매 중단이면({@link EventErrorCode#SALES_ALREADY_PAUSED}), 판매 중이 아니면
     *                                   ({@link EventErrorCode#SALES_NOT_PAUSABLE})
     */
    EventSalesResult pause(PauseSalesCommand command);
}
