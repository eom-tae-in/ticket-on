package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.booking.service.RefundWriter;
import com.ticketon.application.booking.service.RefundWriter.TicketRefundAmount;
import com.ticketon.application.booking.service.TicketPayments;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.out.EventChangeRequestRepository;
import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.eventchange.BookingSettlement;
import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.CancellationInitiator;
import com.ticketon.domain.eventchange.EventChangeErrorCode;
import com.ticketon.domain.eventchange.ForceMajeureExplanation;
import com.ticketon.domain.eventchange.HeldCompensation;
import com.ticketon.domain.eventchange.OrganizerCancellation;
import com.ticketon.domain.eventchange.SessionCancellation;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.payment.PaymentRefund;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketCancellationKind;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회차 단위 취소의 공통 실행부 — 회차 취소 · 행사 취소 · 공연 중단이 모두 이것을 부르고, 처리는 같고 남는 사유만 다르다(docs/04 "회차 취소"). 회차에
 * 표시하고, 예매 건마다 환불 · 배상을 남기고, 초대권을 취소하고, 취소 이력을 남기는 일이 한 트랜잭션이다. 결제 업체의 환불과 알림은 그 뒤에
 * 한다({@link CancellationFollowUp}).
 * <p>
 * <b>잠금 순서</b> — 행사 줄(부르는 쪽) → 회차 줄 → 예매 건 줄(id 순) → 티켓 줄 → 쿠폰 줄. 회차 줄을 잠그면 그 회차의 결제가 새로 확정되지 않아,
 * 그 뒤에 읽은 예매 건이 전부다. 팔았던 자리는 되돌리지 않는다 — 다시 팔 회차가 아니다.
 */
@Component
class SessionCancellationExecutor {

    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final CouponRepository couponRepository;
    private final RefundWriter refundWriter;
    private final OrganizerCancellationRepository cancellationRepository;
    private final EventChangeRequestRepository changeRequestRepository;

    SessionCancellationExecutor(EventRepository eventRepository, EventScheduleRepository scheduleRepository, BookingRepository bookingRepository,
            TicketRepository ticketRepository, PaymentHistoryRepository paymentHistoryRepository, CouponRepository couponRepository,
            RefundWriter refundWriter, OrganizerCancellationRepository cancellationRepository,
            EventChangeRequestRepository changeRequestRepository) {
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.couponRepository = couponRepository;
        this.refundWriter = refundWriter;
        this.cancellationRepository = cancellationRepository;
        this.changeRequestRepository = changeRequestRepository;
    }

    /**
     * 무엇을 어떻게 취소하는지.
     *
     * @param sessionIds  대상 회차
     * @param reason      회차 취소 · 행사 취소 · 공연 중단
     * @param explanation 불가항력의 까닭
     * @param stoppedAt   공연 중단이면 멈춘 시각, 아니면 비어 있다. 중단한 회차는 취소된 회차로 표시하지 않는다
     */
    record Request(Set<Long> sessionIds, TicketCancellationReason reason, CancellationCause cause, Optional<ForceMajeureExplanation> explanation,
            CancellationInitiator initiator, Optional<Instant> stoppedAt) {
    }

    /**
     * 처리한 것.
     *
     * @param schedule      처리한 뒤의 일정
     * @param bookings      정리한 예매 건
     * @param invitationIds 알릴 초대권
     */
    record Executed(Event event, EventSchedule schedule, SessionCancellation cancellation, List<SettledBooking> bookings,
            List<Long> invitationIds) {

        int ticketCount() {
            return bookings.stream().mapToInt(booking -> ticketCountOf(booking.settlement())).sum();
        }

        Money refundTotal() {
            return Money.sum(bookings.stream().map(booking -> booking.settlement().refundTotal()).toList());
        }

        Money compensationTotal() {
            return Money.sum(bookings.stream().map(booking -> booking.settlement().compensationTotal()).toList());
        }
    }

    /**
     * 예매 건 하나에서 한 일.
     *
     * @param refunds 결제 업체에 요청할 환불
     */
    record SettledBooking(Booking booking, BookingSettlement settlement, List<PaymentRefund> refunds) {
    }

    static int ticketCountOf(BookingSettlement settlement) {
        return settlement.cancelledTickets().size() + settlement.keptBundles().size();
    }

    /**
     * 잠근 행사의 회차를 취소하거나 멈춘다.
     *
     * @throws RuleViolationException 불가항력인데 까닭이 없으면, 취소할 수 있는 상태의 행사가 아니면
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Executed execute(Event event, EventSchedule schedule, Request request, Instant now) {
        requireExplanation(request);
        SessionCancellation cancellation = new SessionCancellation(schedule, request.sessionIds(), request.reason(), request.cause());
        scheduleRepository.lockForChange(request.sessionIds());
        EventSchedule saved = mark(event, schedule, request, now);
        withdrawPointlessRequests(saved, now);

        List<SettledBooking> bookings = new ArrayList<>();
        for (long bookingId : ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.BOOKING, request.sessionIds())) {
            settle(cancellation, bookingId, now).ifPresent(bookings::add);
        }
        List<Long> invitationIds = ticketRepository.findParentIdsWithLiveTicketIn(TicketParentKind.INVITATION, request.sessionIds());
        invitationIds.forEach(invitationId -> cancelInvitation(cancellation, invitationId, now));
        cancellationRepository.add(OrganizerCancellation.record(cancellation, saved.eventId(), request.initiator(),
                request.cause() == CancellationCause.FORCE_MAJEURE ? request.explanation().orElseThrow() : null, heldIn(bookings), now));
        return new Executed(event, saved, cancellation, List.copyOf(bookings), invitationIds);
    }

    private static void requireExplanation(Request request) {
        if (request.cause() == CancellationCause.FORCE_MAJEURE && request.explanation().isEmpty()) {
            throw new RuleViolationException(EventChangeErrorCode.FORCE_MAJEURE_EXPLANATION_REQUIRED, "회차 " + request.sessionIds());
        }
    }

    /** 회차에 표시하고 행사 상태를 맞춘다. 중단은 공연을 한 회차라 행사 상태를 바꾸지 않는다. */
    private EventSchedule mark(Event event, EventSchedule schedule, Request request, Instant now) {
        if (request.stoppedAt().isPresent()) {
            request.sessionIds().forEach(sessionId -> schedule.stopSession(sessionId, request.stoppedAt().get()));
            return scheduleRepository.save(schedule, now);
        }
        request.sessionIds().forEach(sessionId -> schedule.cancelSession(sessionId, now));
        EventSchedule saved = scheduleRepository.save(schedule, now);
        if (request.initiator() == CancellationInitiator.ADMIN) {
            event.reflectForcedCancellation(saved, now);
        } else {
            event.reflectSessionCancellation(saved, now);
        }
        eventRepository.save(event);
        return saved;
    }

    /** 승인을 기다리던 연기 · 장소 변경 가운데 회차가 취소돼 의미가 없어진 것을 거둔다. */
    private void withdrawPointlessRequests(EventSchedule schedule, Instant now) {
        changeRequestRepository.findPending(schedule.eventId()).stream().filter(pending -> pending.isPointlessIn(schedule, now)).forEach(pending -> {
            pending.withdraw(now);
            changeRequestRepository.updateStatus(pending);
        });
    }

    private Optional<SettledBooking> settle(SessionCancellation cancellation, long bookingId, Instant now) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElseThrow();
        List<Ticket> tickets = ticketRepository.findByParentForUpdate(TicketParentKind.BOOKING, bookingId);
        int liveTickets = (int) tickets.stream().filter(ticket -> !ticket.isCancelled()).count();
        PaymentHistory history = paymentHistoryRepository.findByBooking(bookingId).orElseThrow();
        BookingSettlement settlement = BookingSettlement.settle(cancellation, tickets, history, now);
        if (settlement.isEmpty()) {
            return Optional.empty();
        }
        settlement.cancelledTickets().forEach(ticketRepository::update);
        settlement.keptBundles().forEach(ticketRepository::update);
        paymentHistoryRepository.appendNew(history);
        int cancelled = settlement.cancelledTickets().size();
        if (cancelled > 0 && TicketCancellationKind.ofCancellation(liveTickets, cancelled).returnsCoupon()) {
            couponRepository.returnUse(bookingId, now);
        }
        List<PaymentRefund> refunds = refundWriter.add(
                new TicketPayments(booking, bookingRepository.findChangePaymentsByNewTicket(bookingId)),
                settlement.refunds().stream().map(share -> new TicketRefundAmount(share.ticket(), share.amount())).toList(),
                cancellation.reason().label(), now);
        return Optional.of(new SettledBooking(booking, settlement, refunds));
    }

    private void cancelInvitation(SessionCancellation cancellation, long invitationId, Instant now) {
        ticketRepository.findByParentForUpdate(TicketParentKind.INVITATION, invitationId).stream()
                .filter(cancellation::affects)
                .filter(cancellation::cancelsWhole)
                .forEach(ticket -> {
                    ticket.cancel(cancellation.reason(), now);
                    ticketRepository.update(ticket);
                });
    }

    private static List<HeldCompensation> heldIn(List<SettledBooking> bookings) {
        return bookings.stream().filter(booking -> booking.settlement().held())
                .flatMap(booking -> booking.settlement().compensations().stream()
                        .map(compensation -> new HeldCompensation(booking.booking().id().orElseThrow(), compensation)))
                .toList();
    }
}
