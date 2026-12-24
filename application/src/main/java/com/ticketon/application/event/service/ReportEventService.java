package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.event.port.in.ReportEventCommand;
import com.ticketon.application.event.port.in.ReportEventUseCase;
import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.application.event.port.out.EventReportRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AudienceAction;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventReport;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 행사 신고 — 관리자의 처리 목록에 올리고 신고자에게 접수를 알린다. */
@Service
public class ReportEventService implements ReportEventUseCase {

    private final AudienceAccountRepository audienceAccountRepository;
    private final EventRepository eventRepository;
    private final EventPageTakedownRepository takedownRepository;
    private final EventReportRepository reportRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    ReportEventService(AudienceAccountRepository audienceAccountRepository, EventRepository eventRepository,
            EventPageTakedownRepository takedownRepository, EventReportRepository reportRepository,
            SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.audienceAccountRepository = audienceAccountRepository;
        this.eventRepository = eventRepository;
        this.takedownRepository = takedownRepository;
        this.reportRepository = reportRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void report(ReportEventCommand command) {
        long audienceAccountId = command.account().id();
        if (!audienceAccountRepository.findById(audienceAccountId).orElseThrow().can(AudienceAction.REPORT)) {
            throw new RuleViolationException(AccountErrorCode.AUDIENCE_SUSPENDED, "관객 " + audienceAccountId);
        }
        Event event = eventRepository.findByPublicAddress(command.publicAddress()).filter(found -> found.status().hasStartedSales())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소"));
        long eventId = event.id().orElseThrow();
        if (takedownRepository.findActive(eventId).isPresent()) {
            throw new NotFoundException(EventErrorCode.EVENT_PAGE_TAKEN_DOWN, "행사 " + eventId);
        }
        if (!reportRepository.add(EventReport.receive(eventId, audienceAccountId, command.reason(), command.content(), clock.instant()))) {
            throw new ConflictException(EventErrorCode.EVENT_REPORT_ALREADY_RECEIVED, "행사 " + eventId + ", 관객 " + audienceAccountId);
        }
        String title = event.basicInformation().title().value();
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(audienceAccountId),
                NotificationKind.REPORT_RECEIVED, new NotificationContent("'%s' 신고를 접수했습니다".formatted(title), """
                        '%s' 신고를 접수했습니다.
                        사유: %s

                        관리자가 확인한 뒤 처리 결과를 이메일로 알려 드립니다. 주최자에게는 신고한 사람도, 접수한 사실도 알리지 않습니다.
                        """.formatted(title, command.reason().label()))));
    }
}
