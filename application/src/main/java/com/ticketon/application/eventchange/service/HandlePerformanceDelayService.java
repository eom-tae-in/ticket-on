package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.RefundSender;
import com.ticketon.application.booking.service.RefundWriter;
import com.ticketon.application.booking.service.RefundWriter.TicketRefundAmount;
import com.ticketon.application.booking.service.TicketPayments;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.in.DelayImpactResult;
import com.ticketon.application.eventchange.port.in.DelayRefundResult;
import com.ticketon.application.eventchange.port.in.EventSessionQuery;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayCommand;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayOnBehalfUseCase;
import com.ticketon.application.eventchange.port.in.HandlePerformanceDelayUseCase;
import com.ticketon.application.eventchange.service.EventChangeEditing.Target;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.eventchange.BookingSettlement.TicketRefundShare;
import com.ticketon.domain.eventchange.DelayableSession;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.PerformanceDelay;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공연 지연 처리 — 판정은 {@link PerformanceDelay}가 한다. 잠금 순서는 회차 취소와 같다(행사 줄 → 회차 줄 → 예매 건 줄 → 티켓 줄). 입장 스캔도 티켓 줄을
 * 잠그므로, 티켓을 잠근 뒤에 읽은 입장 기록으로 대상을 정한다.
 */
@Service
public class HandlePerformanceDelayService implements HandlePerformanceDelayUseCase, HandlePerformanceDelayOnBehalfUseCase {

    private static final String REASON = "공연 지연 환급";

    private final EventChangeEditing editing;
    private final CancellationEstimator estimator;
    private final EventScheduleRepository scheduleRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final RefundWriter refundWriter;
    private final RefundSender refundSender;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final AfterCommitExecution afterCommitExecution;

    HandlePerformanceDelayService(EventChangeEditing editing, CancellationEstimator estimator, EventScheduleRepository scheduleRepository,
            BookingRepository bookingRepository, TicketRepository ticketRepository, EntryRecordRepository entryRecordRepository,
            PaymentHistoryRepository paymentHistoryRepository, RefundWriter refundWriter, RefundSender refundSender,
            SendNotificationUseCase sendNotificationUseCase, AfterCommitExecution afterCommitExecution) {
        this.editing = editing;
        this.estimator = estimator;
        this.scheduleRepository = scheduleRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.refundWriter = refundWriter;
        this.refundSender = refundSender;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.afterCommitExecution = afterCommitExecution;
    }

    /** 예매 건 하나에서 돌려준 것. */
    private record DelayedBooking(Booking booking, List<TicketRefundShare> shares, List<PaymentRefund> refunds) {

        private Money total() {
            return Money.sum(shares.stream().map(TicketRefundShare::amount).toList());
        }
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public DelayImpactResult preview(EventSessionQuery query) {
        return preview(editing.read(query.actingStaff(), query.eventId(), StaffAction.HANDLE_PERFORMANCE_DELAY), query.sessionId());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public DelayImpactResult previewOnBehalf(long eventId, long sessionId) {
        return preview(editing.readForAdmin(eventId), sessionId);
    }

    private DelayImpactResult preview(Target target, long sessionId) {
        target.requireNotSettled();
        DelayableSession session = DelayableSession.of(target.schedule(), sessionId, target.now());
        List<Ticket> tickets = ticketRepository.findByParents(TicketParentKind.BOOKING, bookingIdsOf(sessionId)).stream()
                .filter(ticket -> usableOn(ticket, sessionId)).toList();
        List<Ticket> entered = enteredAmong(tickets, sessionId);
        List<TicketRefundShare> shares = PerformanceDelay.sharesOf(entered, sessionId);
        return new DelayImpactResult(EventChangeText.dayOf(target.schedule(), sessionId), EventChangeText.startOf(target.schedule(), sessionId),
                session.times().startsAt(), session.refundableFrom(), session.closesAt(), entered.size(), tickets.size() - entered.size(),
                estimator.linesOf(target.eventId(), shares), Money.sum(shares.stream().map(TicketRefundShare::amount).toList()).won());
    }

    @Override
    @Transactional
    public DelayRefundResult handle(HandlePerformanceDelayCommand command) {
        return handle(editing.lock(command.actingStaff(), command.eventId(), StaffAction.HANDLE_PERFORMANCE_DELAY), command.sessionId(),
                command.actualStart());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public DelayRefundResult handleOnBehalf(long eventId, long sessionId, Instant actualStart) {
        return handle(editing.lockForAdmin(eventId), sessionId, actualStart);
    }

    private DelayRefundResult handle(Target target, long sessionId, Instant actualStart) {
        target.requireNotSettled();
        PerformanceDelay delay = DelayableSession.of(target.schedule(), sessionId, target.now()).startedAt(actualStart);
        scheduleRepository.lockForChange(Set.of(sessionId));
        List<DelayedBooking> bookings = new ArrayList<>();
        for (long bookingId : bookingIdsOf(sessionId)) {
            refund(bookingId, sessionId, target.now()).ifPresent(bookings::add);
        }
        if (bookings.isEmpty()) {
            throw new RuleViolationException(EventChangeErrorCode.NO_ENTERED_TICKET, "회차 " + sessionId);
        }
        target.schedule().recordSessionActualStart(sessionId, delay.actualStart());
        scheduleRepository.save(target.schedule(), target.now());
        DelayRefundResult result = new DelayRefundResult(bookings.stream().mapToInt(booking -> booking.shares().size()).sum(),
                Money.sum(bookings.stream().map(DelayedBooking::total).toList()).won());
        String session = EventChangeText.shortDateOf(target.schedule(), sessionId);
        editing.record(target, "공연 지연 처리: %s (%d분, %d장 환급)".formatted(session, delay.delay().toMinutes(), result.tickets()));
        followUp(target, session, delay, bookings);
        return result;
    }

    private Optional<DelayedBooking> refund(long bookingId, long sessionId, Instant now) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
        List<Ticket> entered = enteredAmong(ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, bookingId).stream()
                .filter(ticket -> usableOn(ticket, sessionId)).toList(), sessionId);
        if (entered.isEmpty()) {
            return Optional.empty();
        }
        PaymentHistory history = paymentHistoryRepository.findByBooking(bookingId).orElseThrow();
        List<TicketRefundShare> shares = PerformanceDelay.refund(entered, sessionId, history, now);
        entered.forEach(ticketRepository::update);
        paymentHistoryRepository.appendNew(history);
        List<PaymentRefund> refunds = refundWriter.add(new TicketPayments(booking, bookingRepository.findChangePaymentsByNewTicket(bookingId)),
                shares.stream().map(share -> new TicketRefundAmount(share.ticket(), share.amount())).toList(), REASON, now);
        return Optional.of(new DelayedBooking(booking, shares, refunds));
    }

    private void followUp(Target target, String session, PerformanceDelay delay, List<DelayedBooking> bookings) {
        String task = REASON + " · 행사 " + target.eventId();
        afterCommitExecution.run(task, () -> AfterCommitExecution.forEach(task,
                bookings.stream().flatMap(booking -> booking.refunds().stream()).toList(), refundSender::send));
        afterCommitExecution.run(task + " 알림", () -> AfterCommitExecution.forEach(task + " 알림", bookings,
                booking -> sendNotificationUseCase.send(noticeOf(target, session, delay, booking))));
    }

    private static SendNotificationCommand noticeOf(Target target, String session, PerformanceDelay delay, DelayedBooking delayed) {
        return new SendNotificationCommand(NotificationRecipient.audience(delayed.booking().audienceAccountId()), NotificationKind.DELAY_REFUNDED,
                new NotificationContent("'%s' 공연 지연으로 입장료 일부를 돌려드립니다".formatted(target.title()), """
                        '%s' %s 공연이 예정보다 %d분 늦게 시작해 입장료의 10%%를 돌려드립니다.
                        환급 금액: %s (티켓 %d매)
                        예매번호: %s

                        티켓은 그대로 유효합니다. 결제하신 수단으로 환불하며, 카드사에 따라 며칠 뒤에 반영될 수 있습니다.
                        """.formatted(target.title(), session, delay.delay().toMinutes(), EventChangeText.won(delayed.total()),
                        delayed.shares().size(), delayed.booking().number().shown())));
    }

    private List<Long> bookingIdsOf(long sessionId) {
        return ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.BOOKING, Set.of(sessionId));
    }

    private static boolean usableOn(Ticket ticket, long sessionId) {
        return !ticket.isCancelled()
                && ticket.sessions().stream().anyMatch(session -> session.sessionId() == sessionId && !session.isForfeited());
    }

    private List<Ticket> enteredAmong(List<Ticket> tickets, long sessionId) {
        Map<Long, Set<Long>> entered = entryRecordRepository.findEnteredSessionIds(
                tickets.stream().map(ticket -> ticket.id().orElseThrow()).toList());
        return tickets.stream().filter(ticket -> entered.getOrDefault(ticket.id().orElseThrow(), Set.of()).contains(sessionId)).toList();
    }
}
