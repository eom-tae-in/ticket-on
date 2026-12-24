package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.in.DecideHeldCompensationCommand;
import com.ticketon.application.eventchange.port.in.DecideHeldCompensationUseCase;
import com.ticketon.application.eventchange.port.in.HeldCompensationDecisionResult;
import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.HeldCompensation;
import com.ticketon.domain.eventchange.OrganizerCancellation;
import com.ticketon.domain.eventchange.TicketCompensation;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 보류한 배상 정하기 — 취소 이력 줄, 예매 건 줄(id 순) 순서로 잠근다. 이력 줄을 잠가 두 관리자가 함께 눌러도 하나만 된다. */
@Service
public class DecideHeldCompensationService implements DecideHeldCompensationUseCase {

    private final OrganizerCancellationRepository cancellationRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final AfterCommitExecution afterCommitExecution;
    private final Clock clock;

    DecideHeldCompensationService(OrganizerCancellationRepository cancellationRepository, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, SendNotificationUseCase sendNotificationUseCase,
            AfterCommitExecution afterCommitExecution, Clock clock) {
        this.cancellationRepository = cancellationRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.afterCommitExecution = afterCommitExecution;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public HeldCompensationDecisionResult decide(DecideHeldCompensationCommand command) {
        OrganizerCancellation cancellation = cancellationRepository.findByIdForUpdate(command.cancellationId())
                .orElseThrow(() -> new NotFoundException(EventChangeErrorCode.CANCELLATION_NOT_FOUND, "취소 " + command.cancellationId()));
        Instant now = clock.instant();
        if (command.pays()) {
            cancellation.pay(now);
        } else {
            cancellation.exempt(now);
        }
        cancellationRepository.updateDecision(cancellation);
        Map<Long, List<HeldCompensation>> heldByBooking = cancellation.heldCompensations().stream()
                .collect(Collectors.groupingBy(HeldCompensation::bookingId, TreeMap::new, Collectors.toList()));
        if (command.pays()) {
            heldByBooking.forEach((bookingId, held) -> pay(bookingId, held, now));
        }
        HeldCompensationNotices notices = noticesOf(cancellation);
        List<Booking> bookings = heldByBooking.keySet().stream().map(bookingId -> bookingRepository.findById(bookingId).orElseThrow()).toList();
        String task = "불가항력 확인 결과 알림 · 취소 " + command.cancellationId();
        afterCommitExecution.run(task, () -> {
            AfterCommitExecution.forEach(task, List.of(notices.toOrganizer()), sendNotificationUseCase::send);
            AfterCommitExecution.forEach(task, notices.toBookers(bookings), sendNotificationUseCase::send);
        });
        return new HeldCompensationDecisionResult(notices.target(), cancellation.heldTotal(), now);
    }

    private void pay(long bookingId, List<HeldCompensation> held, Instant now) {
        bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, bookingId);
        PaymentHistory history = paymentHistoryRepository.findByBooking(bookingId).orElseThrow();
        for (TicketCompensation compensation : held.stream().map(HeldCompensation::compensation).toList()) {
            history.recordCompensation(compensation.refundCause(),
                    tickets.stream().filter(ticket -> compensation.ticketIds().contains(ticket.id().orElseThrow())).toList(),
                    compensation.amount(), now);
        }
        paymentHistoryRepository.appendNew(history);
    }

    private HeldCompensationNotices noticesOf(OrganizerCancellation cancellation) {
        Event event = eventRepository.findById(cancellation.eventId()).orElseThrow();
        return new HeldCompensationNotices(event, scheduleRepository.findByEventId(cancellation.eventId()).orElseThrow(), cancellation);
    }
}
