package com.ticketon.application.eventchange.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.event.port.out.FloorPlanRepository;
import com.ticketon.application.eventchange.port.in.CancellationImpact;
import com.ticketon.application.eventchange.port.in.CancellationImpact.RefundLine;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.FloorPlan;
import com.ticketon.domain.eventchange.BookingSettlement;
import com.ticketon.domain.eventchange.BookingSettlement.TicketRefundShare;
import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.SessionCancellation;
import com.ticketon.domain.payment.PaymentHistory;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 취소하면 얼마를 돌려주는지 — 실행할 때와 같은 계산({@link BookingSettlement})을 저장하지 않고 해 본다. */
@Component
class CancellationEstimator {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final FloorPlanRepository floorPlanRepository;

    CancellationEstimator(BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, FloorPlanRepository floorPlanRepository) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.floorPlanRepository = floorPlanRepository;
    }

    CancellationImpact estimate(EventSchedule schedule, Set<Long> sessionIds, TicketCancellationReason reason, Instant now) {
        SessionCancellation cancellation = new SessionCancellation(schedule, sessionIds, reason, CancellationCause.ORGANIZER_CIRCUMSTANCES);
        Map<Long, List<Ticket>> ticketsByBooking = ticketsByParent(TicketParentKind.BOOKING, sessionIds);
        Set<Long> bookers = new HashSet<>(bookingRepository.findAudienceAccountIds(ticketsByBooking.keySet()).values());
        Map<Long, PaymentHistory> histories = paymentHistoryRepository.findByBookings(ticketsByBooking.keySet());
        List<BookingSettlement> settlements = ticketsByBooking.entrySet().stream()
                .map(booking -> BookingSettlement.settle(cancellation, booking.getValue(), histories.get(booking.getKey()), now)).toList();
        long invitationTickets = ticketsByParent(TicketParentKind.INVITATION, sessionIds).values().stream().flatMap(List::stream)
                .filter(cancellation::affects).count();
        return new CancellationImpact(bookers.size(), settlements.stream().mapToInt(SessionCancellationExecutor::ticketCountOf).sum(),
                (int) invitationTickets, linesOf(schedule.eventId(), settlements.stream().flatMap(booking -> booking.refunds().stream()).toList()),
                Money.sum(settlements.stream().map(BookingSettlement::refundTotal).toList()).won(),
                Money.sum(settlements.stream().map(BookingSettlement::compensationTotal).toList()).won());
    }

    private Map<Long, List<Ticket>> ticketsByParent(TicketParentKind kind, Set<Long> sessionIds) {
        return ticketRepository.findByParents(kind, ticketRepository.findParentIdsWithLiveTicketIn(kind, sessionIds)).stream()
                .collect(Collectors.groupingBy(ticket -> ticket.parent().id(), LinkedHashMap::new, Collectors.toList()));
    }

    /** 구역과 금액이 같은 것끼리 묶는다 — 도면의 구역 순서, 비싼 것부터. */
    List<RefundLine> linesOf(long eventId, List<TicketRefundShare> refunds) {
        FloorPlan floorPlan = floorPlanRepository.findByEventId(eventId);
        return floorPlan.zones().stream()
                .flatMap(zone -> refunds.stream().filter(refund -> refund.ticket().zoneId() == zone.id().orElseThrow())
                        .collect(Collectors.groupingBy(refund -> refund.amount().won(), Collectors.counting()))
                        .entrySet().stream()
                        .sorted(Map.Entry.<Long, Long>comparingByKey(Comparator.reverseOrder()))
                        .map(sameAmount -> new RefundLine(zone.name().value(), sameAmount.getValue().intValue(), sameAmount.getKey())))
                .toList();
    }
}
