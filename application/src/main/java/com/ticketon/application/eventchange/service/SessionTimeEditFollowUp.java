package com.ticketon.application.eventchange.service;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.service.AffectedTickets.Affected;
import com.ticketon.domain.event.SessionTimesChanged;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import java.time.Clock;
import java.util.Set;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영진이 회차 시간을 바꾸면 이미 산 표에 공제 면제를 붙이고 알린다 — 표가 없는 회차는 조용히 바뀐다(docs/04 "예매가 열린 뒤 수정 범위"). 언제까지 바꿀 수
 * 있는지는 행사가 이미 확인했다. 일정을 고친 트랜잭션 안에서 돈다.
 */
@Component
class SessionTimeEditFollowUp {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final AffectedTickets affectedTickets;
    private final ChangeNoticeSender noticeSender;
    private final ScheduleChangeNotices notices;
    private final Clock clock;

    SessionTimeEditFollowUp(EventRepository eventRepository, EventScheduleRepository scheduleRepository, AffectedTickets affectedTickets,
            ChangeNoticeSender noticeSender, ScheduleChangeNotices notices, Clock clock) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.affectedTickets = affectedTickets;
        this.noticeSender = noticeSender;
        this.notices = notices;
        this.clock = clock;
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void sessionTimesChanged(SessionTimesChanged changed) {
        Set<Long> sessionIds = changed.before().keySet();
        scheduleRepository.lockForChange(sessionIds);
        Affected affected = affectedTickets.exemptForChange(changed.eventId(), sessionIds, DeductionExemptionCause.SESSION_TIME_CHANGE,
                clock.instant());
        if (affected.isEmpty()) {
            return;
        }
        noticeSender.start(affected, notices.timesChanged(NotificationKind.SESSION_TIME_CHANGED,
                eventRepository.findById(changed.eventId()).orElseThrow(), scheduleRepository.findByEventId(changed.eventId()).orElseThrow(),
                changed.before(), null));
    }
}
