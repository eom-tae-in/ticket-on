package com.ticketon.application.event.port.in;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;

/** 관객의 행사 신고 — 들어오는 포트(docs/01 "신고"). 신고자에게만 접수를 알리고 주최자에게는 알리지 않는다. */
public interface ReportEventUseCase {

    /**
     * @throws NotFoundException      없거나 작성 중이거나 페이지가 내려간 행사면({@link EventErrorCode#EVENT_NOT_FOUND},
     *                                {@link EventErrorCode#EVENT_PAGE_TAKEN_DOWN})
     * @throws RuleViolationException 이용 정지 중이면
     * @throws ConflictException      같은 사유의 신고가 아직 확인 중이면({@link EventErrorCode#EVENT_REPORT_ALREADY_RECEIVED})
     */
    void report(ReportEventCommand command);
}
