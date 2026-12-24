package com.ticketon.application.booking.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.booking.port.in.BookingSummaryResult;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.GetBookingSummaryUseCase;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketParentKind;
import java.util.List;
import org.springframework.stereotype.Service;

/** 예매 완료 화면을 읽는다. */
@Service
public class GetBookingSummaryService implements GetBookingSummaryUseCase {

    private final OwnBookingReader ownBookingReader;
    private final TicketRepository ticketRepository;
    private final EventForSaleReader eventForSaleReader;
    private final AudienceAccountRepository audienceAccountRepository;

    GetBookingSummaryService(OwnBookingReader ownBookingReader, TicketRepository ticketRepository, EventForSaleReader eventForSaleReader,
            AudienceAccountRepository audienceAccountRepository) {
        this.ownBookingReader = ownBookingReader;
        this.ticketRepository = ticketRepository;
        this.eventForSaleReader = eventForSaleReader;
        this.audienceAccountRepository = audienceAccountRepository;
    }

    @Override
    public BookingSummaryResult get(OwnBookingQuery query) {
        Booking booking = ownBookingReader.readPaid(query.account(), query.bookingId());
        List<Ticket> tickets = ticketRepository.findByParent(TicketParentKind.BOOKING, query.bookingId());
        TicketsOnSale texts = new TicketsOnSale(eventForSaleReader.read(booking.eventId()));
        return new BookingSummaryResult(query.bookingId(), booking.number().shown(), BookingNoticeText.eventTitleOf(texts.sale()),
                texts.sale().event().basicInformation().venue().name(), texts.sessionsOf(tickets),
                tickets.stream().map(texts::labelOf).toList(), tickets.getFirst().id().orElseThrow(), booking.amount().won(),
                audienceAccountRepository.findById(query.account().id()).orElseThrow().personalInformation().phoneNumber().masked(),
                PaymentErrorRefund.appliedTo(tickets));
    }
}
