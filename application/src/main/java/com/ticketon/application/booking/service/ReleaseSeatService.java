package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ReleaseSeatCommand;
import com.ticketon.application.booking.port.in.ReleaseSeatUseCase;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 좌석 하나 놓기 — 행사를 먼저 읽고({@link EventForSaleReader}) 선점을 잠근 트랜잭션에서 고친다({@link SeatHoldWriter}). */
@Service
public class ReleaseSeatService implements ReleaseSeatUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final Clock clock;

    ReleaseSeatService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, SeatHoldWriter seatHoldWriter, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult release(ReleaseSeatCommand command) {
        long eventId = ownSeatHoldReader.read(command.account(), command.holdId()).eventId();
        EventForSale sale = eventForSaleReader.read(eventId);
        SeatHold hold = seatHoldWriter.releaseSeat(command.account().id(), command.holdId(), command.seatId());
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
