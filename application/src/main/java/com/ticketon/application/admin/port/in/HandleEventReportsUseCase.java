package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventReportStatus;

/** 신고 처리 — 들어오는 포트(docs/01 "신고"). 한 행사의 기다리는 신고를 함께 보고 함께 닫는다. */
public interface HandleEventReportsUseCase {

    /** @throws NotFoundException 없는 행사거나 기다리는 신고가 없으면({@link EventErrorCode#EVENT_REPORT_NOT_FOUND}) */
    EventReportsReviewResult get(AccountRef admin, long eventId);

    /**
     * 결과를 정해 닫는다. 수정 요청이나 페이지 내리기처럼 행사에 조치하면 신고도 함께 닫히므로, 이 길은 문제가 없거나 다른 곳에서 조치했을 때 쓴다.
     *
     * @throws NotFoundException {@link #get}과 같다
     */
    void close(AccountRef admin, long eventId, EventReportStatus result);
}
