package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.OpenAlertCommand;
import com.ticketon.application.event.port.in.OpenAlertResult;
import com.ticketon.application.event.port.in.OpenAlertUseCase;
import com.ticketon.application.event.port.in.OpenAlertsResult;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.OpenAlertRepository;
import com.ticketon.application.notification.port.out.NotificationSettingsRepository;
import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.notification.NotificationKind;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 예매 오픈 알림 신청. 행사 상세를 볼 수 있는 관객만 신청한다. */
@Service
public class OpenAlertService implements OpenAlertUseCase {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final OpenAlertRepository openAlertRepository;
    private final NotificationSettingsRepository settingsRepository;
    private final Clock clock;

    OpenAlertService(EventRepository eventRepository, EventScheduleRepository scheduleRepository, OpenAlertRepository openAlertRepository,
            NotificationSettingsRepository settingsRepository, Clock clock) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.openAlertRepository = openAlertRepository;
        this.settingsRepository = settingsRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public OpenAlertResult get(OpenAlertCommand command) {
        long audienceAccountId = command.account().id();
        return new OpenAlertResult(openAlertRepository.isRequested(idOf(find(command)), audienceAccountId), isReceiving(audienceAccountId));
    }

    @Override
    @Transactional
    public OpenAlertResult request(OpenAlertCommand command) {
        long eventId = idOf(find(command));
        // 행사 줄을 잠가, 그사이 열리거나 지워진 행사에 신청이 남지 않게 한다
        Event event = eventRepository.findByIdForUpdate(eventId)
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
        requireViewable(event, command);
        Instant now = clock.instant();
        event.requireOpenAlertAvailable(scheduleRepository.findByEventId(eventId).orElseThrow(), now);
        long audienceAccountId = command.account().id();
        openAlertRepository.add(eventId, audienceAccountId, now);
        return new OpenAlertResult(true, isReceiving(audienceAccountId));
    }

    @Override
    @Transactional
    public void cancel(OpenAlertCommand command) {
        eventRepository.findByPublicAddress(command.publicAddress())
                .ifPresent(event -> openAlertRepository.remove(idOf(event), command.account().id()));
    }

    @Override
    @Transactional(readOnly = true)
    public OpenAlertsResult list(AccountRef account) {
        if (account.kind() != AccountKind.AUDIENCE) {
            throw new IllegalArgumentException("관객 계정의 신청 목록만 조회합니다: " + account.principalName());
        }
        return new OpenAlertsResult(openAlertRepository.findRequestedBy(account.id()), isReceiving(account.id()));
    }

    private boolean isReceiving(long audienceAccountId) {
        return settingsRepository.findByAudienceAccountId(audienceAccountId).receives(NotificationKind.BOOKING_OPENED);
    }

    private Event find(OpenAlertCommand command) {
        Event event = eventRepository.findByPublicAddress(command.publicAddress())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소"));
        requireViewable(event, command);
        return event;
    }

    private static void requireViewable(Event event, OpenAlertCommand command) {
        if (!event.status().hasStartedSales()) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소 — 작성 중");
        }
        if (!event.visibility().isViewableWith(command.viewingPass())) {
            throw new PermissionDeniedException(EventErrorCode.EVENT_PASSWORD_NEEDED, "행사 " + idOf(event));
        }
    }

    private static long idOf(Event event) {
        return event.id().orElseThrow();
    }
}
