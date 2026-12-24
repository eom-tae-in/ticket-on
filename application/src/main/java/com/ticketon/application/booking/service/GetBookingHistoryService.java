package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingHistoryResult;
import com.ticketon.application.booking.port.in.BookingHistoryResult.BookingLine;
import com.ticketon.application.booking.port.in.BookingHistoryResult.EventCard;
import com.ticketon.application.booking.port.in.BookingHistoryResult.ForfeitedDay;
import com.ticketon.application.booking.port.in.BookingHistoryResult.TicketLine;
import com.ticketon.application.booking.port.in.GetBookingHistoryQuery;
import com.ticketon.application.booking.port.in.GetBookingHistoryUseCase;
import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.checkin.port.out.EntryRecordRepository;
import com.ticketon.application.payment.port.out.PaymentHistoryRepository;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BundleDayForfeit;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketDisplay;
import com.ticketon.domain.ticket.TicketParentKind;
import com.ticketon.domain.ticket.TicketSession;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 예매 내역 — 결제를 마친 예매 건을 행사로 묶는다. 한 관객의 예매 건은 많지 않아 행사마다 지금 일정과 도면을 읽어 표기를 만든다. */
@Service
public class GetBookingHistoryService implements GetBookingHistoryUseCase {

    private final BookingRepository bookingRepository;
    private final TicketRepository ticketRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final EntryRecordRepository entryRecordRepository;
    private final EventForSaleReader eventForSaleReader;
    private final BundleDayForfeits bundleDayForfeits;
    private final Clock clock;

    GetBookingHistoryService(BookingRepository bookingRepository, TicketRepository ticketRepository,
            PaymentHistoryRepository paymentHistoryRepository, EntryRecordRepository entryRecordRepository, EventForSaleReader eventForSaleReader,
            BundleDayForfeits bundleDayForfeits, Clock clock) {
        this.bookingRepository = bookingRepository;
        this.ticketRepository = ticketRepository;
        this.paymentHistoryRepository = paymentHistoryRepository;
        this.entryRecordRepository = entryRecordRepository;
        this.eventForSaleReader = eventForSaleReader;
        this.bundleDayForfeits = bundleDayForfeits;
        this.clock = clock;
    }

    @Override
    public BookingHistoryResult get(GetBookingHistoryQuery query) {
        Instant now = clock.instant();
        List<Booking> bookings = bookingRepository.findPaidByAudience(query.account().id());
        if (bookings.isEmpty()) {
            return new BookingHistoryResult(List.of(), List.of());
        }
        Map<Long, List<Ticket>> ticketsByBooking = ticketRepository
                .findByParents(TicketParentKind.BOOKING, bookings.stream().map(booking -> booking.id().orElseThrow()).toList()).stream()
                .collect(Collectors.groupingBy(ticket -> ticket.parent().id()));
        Map<Long, List<Booking>> bookingsByEvent = bookings.stream()
                .collect(Collectors.groupingBy(Booking::eventId, LinkedHashMap::new, Collectors.toList()));
        List<EventCard> upcoming = new ArrayList<>();
        List<EventCard> past = new ArrayList<>();
        Map<Long, Set<Long>> enteredSessionIds = entryRecordRepository
                .findEnteredSessionIds(ticketsByBooking.values().stream().flatMap(List::stream).map(ticket -> ticket.id().orElseThrow()).toList());
        bookingsByEvent.forEach((eventId, ofEvent) -> {
            TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(eventId), enteredSessionIds);
            List<Ticket> tickets = ofEvent.stream().flatMap(booking -> ticketsByBooking.get(booking.id().orElseThrow()).stream()).toList();
            boolean over = tickets.stream().allMatch(ticket -> ticket.isCancelled() || texts.hasEnded(ticket, now));
            (over ? past : upcoming).add(cardOf(texts, ofEvent, tickets, ticketsByBooking, now));
        });
        return new BookingHistoryResult(upcoming, past);
    }

    private EventCard cardOf(TicketsOnSale texts, List<Booking> bookings, List<Ticket> tickets, Map<Long, List<Ticket>> ticketsByBooking,
            Instant now) {
        EventForSale sale = texts.sale();
        List<Ticket> valid = tickets.stream().filter(ticket -> !ticket.isCancelled()).toList();
        BundleDayForfeits.OfEvent forfeits = bundleDayForfeits.of(sale, texts.enteredSessionIds());
        List<BookingLine> lines = bookings.stream()
                .map(booking -> lineOf(texts, forfeits, booking, ticketsByBooking.get(booking.id().orElseThrow()), now)).toList();
        return new EventCard(sale.event().publicAddress().value(), BookingNoticeText.eventTitleOf(sale),
                sale.event().basicInformation().venue().name(), texts.sessionsOf(valid.isEmpty() ? tickets : valid), valid.size(), lines);
    }

    private BookingLine lineOf(TicketsOnSale texts, BundleDayForfeits.OfEvent forfeits, Booking booking, List<Ticket> tickets, Instant now) {
        long bookingId = booking.id().orElseThrow();
        List<TicketLine> lines = tickets.stream()
                .sorted(Comparator.comparing(Ticket::isCancelled).thenComparing(Ticket::sequence))
                .map(ticket -> ticketOf(texts, ticket, now, forfeits.openSessionIds(ticket, booking, now))).toList();
        return new BookingLine(bookingId, booking.number().shown(), booking.paidAt().orElseThrow(), texts.sale().bundleNameOf(booking), lines,
                paymentHistoryRepository.findByBooking(bookingId).orElseThrow().netPaidAmount().won());
    }

    private static TicketLine ticketOf(TicketsOnSale texts, Ticket ticket, Instant now, List<Long> forfeitableSessionIds) {
        TicketDisplay display = texts.displayOf(ticket, now);
        return new TicketLine(ticket.id().orElseThrow(), texts.labelOf(ticket), ticket.number().shortValue(), ticket.paidAmount().won(),
                ticket.appliedDiscountKind(), display.status(), display.label(), display.showsQrAndShareButtons(), texts.sessionsOf(ticket),
                forfeitedDaysOf(texts, ticket), forfeitableSessionIds.stream().map(texts::dateOf).sorted().toList());
    }

    private static List<ForfeitedDay> forfeitedDaysOf(TicketsOnSale texts, Ticket ticket) {
        return ticket.sessions().stream().filter(TicketSession::isForfeited)
                .map(session -> {
                    BundleDayForfeit amounts = BundleDayForfeit.of(ticket, session.sessionId());
                    return new ForfeitedDay(texts.dateOf(session.sessionId()), amounts.refundAmount().won(), amounts.compensation().won());
                })
                .sorted(Comparator.comparing(ForfeitedDay::date)).toList();
    }
}
