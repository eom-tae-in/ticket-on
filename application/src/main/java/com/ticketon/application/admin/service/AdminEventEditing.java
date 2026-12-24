package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 관리자가 행사 하나에 조치하는 흐름이 함께 쓰는 차례 — 권한 확인, 행사 줄 잠금, 일정 읽기. 부르는 유스케이스의 트랜잭션 안에서 돈다. */
@Component
class AdminEventEditing {

    private final AdminAccountRepository adminAccountRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final Clock clock;

    AdminEventEditing(AdminAccountRepository adminAccountRepository, EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.clock = clock;
    }

    /**
     * 조치할 행사.
     *
     * @param schedule 회차 방식도 고르지 않은 작성 중 행사면 비어 있다
     * @param now      행사 줄을 잠근 뒤의 시각
     */
    record Target(AccountRef admin, Event event, Optional<EventSchedule> schedule, Instant now) {

        long eventId() {
            return event.id().orElseThrow();
        }

        String title() {
            return event.basicInformation().title().value();
        }

        /** 지금 시각을 반영한 상태. */
        EventStatus status() {
            return schedule.map(existing -> event.statusAt(existing, now)).orElseGet(event::status);
        }
    }

    AdminAccount permitted(AccountRef admin, AdminAction action) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(action);
        return account;
    }

    /** @throws NotFoundException 없거나 지운 행사면 */
    Target lock(AccountRef admin, AdminAction action, long eventId) {
        AccountRef permitted = permitted(admin, action).accountRef();
        return target(permitted, eventRepository.findByIdForUpdate(eventId), eventId);
    }

    /** 잠그지 않고 읽는다. */
    Target read(AccountRef admin, AdminAction action, long eventId) {
        return target(permitted(admin, action).accountRef(), eventRepository.findById(eventId), eventId);
    }

    private Target target(AccountRef admin, Optional<Event> found, long eventId) {
        Event event = found.orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId));
        return new Target(admin, event, scheduleRepository.findByEventId(eventId), clock.instant());
    }
}
