package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.application.booking.port.in.StartBookingChangeCommand;
import com.ticketon.application.booking.port.in.StartBookingChangeUseCase;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.TicketReplacement;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 변경할 자리 고르기 시작 — 새 예매의 시작과 같은 트랜잭션을 쓴다({@link SeatHoldWriter#startForChange}). 산 표라 행사 암호는 다시 묻지 않는다. */
@Service
public class StartBookingChangeService implements StartBookingChangeUseCase {

    private final OwnBookingReader ownBookingReader;
    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final Clock clock;

    StartBookingChangeService(OwnBookingReader ownBookingReader, EventForSaleReader eventForSaleReader, SeatHoldWriter seatHoldWriter,
            Clock clock) {
        this.ownBookingReader = ownBookingReader;
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult start(StartBookingChangeCommand command) {
        Booking booking = ownBookingReader.readPaid(command.account(), command.bookingId());
        EventForSale sale = eventForSaleReader.read(booking.eventId());
        SeatHold hold = seatHoldWriter.startForChange(sale, command.account().id(), BookingSelection.session(command.sessionId()),
                new TicketReplacement(command.bookingId(), command.ticketIds()));
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
