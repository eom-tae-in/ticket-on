package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.EventSalesResult;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SalesPause;
import com.ticketon.domain.event.SalesPauseReason;
import com.ticketon.domain.event.SalesResumeOption;
import java.time.Instant;
import java.util.Optional;

/** 행사 → 판매 상태 결과. */
final class EventSalesResults {

    private EventSalesResults() {
    }

    /** @param schedule 그 행사의 일정. 작성 중이라 아직 없으면 비어 있다 — 작성 중에는 시간이 상태를 바꾸지 않는다 */
    static EventSalesResult of(Event event, Optional<EventSchedule> schedule, Instant now) {
        EventStatus status = schedule.map(found -> event.statusAt(found, now)).orElse(event.status());
        SalesResumeOption resumeOption = schedule.map(found -> event.salesResumeOption(found, now)).orElse(SalesResumeOption.NOT_PAUSED);
        Optional<SalesPause> pause = event.activeOrganizerPause().filter(ignored -> status == EventStatus.SALES_PAUSED);
        return new EventSalesResult(status, status == EventStatus.ON_SALE, resumeOption, pause.map(SalesPause::pausedAt).orElse(null),
                pause.map(SalesPause::reason).map(SalesPauseReason::value).orElse(null));
    }
}
