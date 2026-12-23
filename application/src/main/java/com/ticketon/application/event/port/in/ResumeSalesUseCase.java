package com.ticketon.application.event.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 판매 재개 — 들어오는 포트. 관리자 조치로 멈춘 판매는 주최자가 풀 수 없다(docs/01 "관리자가 멈춘 판매는 주최자가 풀 수 없습니다"). 운영진 누구나 하고
 * 조작 기록에 남는다.
 */
public interface ResumeSalesUseCase {

    /**
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE})
     * @throws NotFoundException         없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     * @throws RuleViolationException    판매가 끝난 뒤면({@link EventErrorCode#SALES_ALREADY_CLOSED}), 판매 중단이 아니면
     *                                   ({@link EventErrorCode#SALES_NOT_PAUSED}), 관리자 조치가 걸려 있으면
     *                                   ({@link EventErrorCode#SALES_HELD_BY_ADMIN})
     */
    EventSalesResult resume(ResumeSalesCommand command);
}
