package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancelUnconfirmedTicketsCommand;
import com.ticketon.application.booking.port.in.CancelUnconfirmedTicketsUseCase;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 정가로 진행하지 않기 — 행사를 먼저 읽고({@link EventForSaleReader}) 선점을 잠근 트랜잭션에서 고친다({@link SeatHoldWriter}). */
@Service
public class CancelUnconfirmedTicketsService implements CancelUnconfirmedTicketsUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final Clock clock;

    CancelUnconfirmedTicketsService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader,
            SeatHoldWriter seatHoldWriter, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult cancel(CancelUnconfirmedTicketsCommand command) {
        long eventId = ownSeatHoldReader.read(command.account(), command.holdId()).eventId();
        EventForSale sale = eventForSaleReader.read(eventId);
        SeatHold hold = seatHoldWriter.cancelUnconfirmed(command.account().id(), command.holdId());
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
