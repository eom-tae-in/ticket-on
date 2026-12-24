package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.SendDayBeforeRemindersUseCase;
import com.ticketon.application.booking.port.out.DayBeforeReminderRepository;
import com.ticketon.application.booking.query.DayBeforeReminder;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.policy.RecordRetentionPolicy;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** 보낼 리마인더를 모아 하나씩 보낸다. 한 명이 실패해도 나머지는 받고, 실패한 것은 다시 돌리면 보낸다. */
@Service
public class SendDayBeforeRemindersService implements SendDayBeforeRemindersUseCase {

    private final DayBeforeReminderRepository reminderRepository;
    private final EventForSaleReader eventReader;
    private final DayBeforeReminderSender sender;
    private final Clock clock;

    SendDayBeforeRemindersService(DayBeforeReminderRepository reminderRepository, EventForSaleReader eventReader,
            DayBeforeReminderSender sender, Clock clock) {
        this.reminderRepository = reminderRepository;
        this.eventReader = eventReader;
        this.sender = sender;
        this.clock = clock;
    }

    @Override
    public int sendForTomorrow() {
        LocalDate today = KoreanTime.toDate(clock.instant());
        LocalDate tomorrow = today.plusDays(1);
        int sent = 0;
        List<RuntimeException> failures = new ArrayList<>();
        EventForSale sale = null;
        for (DayBeforeReminder reminder : reminderRepository.findUnsentFor(tomorrow)) {
            try {
                if (sale == null || sale.eventId() != reminder.eventId()) {
                    sale = eventReader.read(reminder.eventId());
                }
                if (sender.send(sale, reminder, tomorrow, clock.instant())) {
                    sent++;
                }
            } catch (RuntimeException failure) {
                failures.add(failure);
            }
        }
        reminderRepository.deleteBefore(today.minus(RecordRetentionPolicy.AUXILIARY_RECORD_RETENTION));
        if (!failures.isEmpty()) {
            IllegalStateException failure = new IllegalStateException("공연 전날 리마인더 %d건을 보내지 못했습니다(보낸 것 %d건)"
                    .formatted(failures.size(), sent), failures.getFirst());
            failures.stream().skip(1).forEach(failure::addSuppressed);
            throw failure;
        }
        return sent;
    }
}
