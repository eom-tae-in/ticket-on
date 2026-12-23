package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.HoldSeatCommand;
import com.ticketon.application.booking.port.in.HoldSeatUseCase;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import org.springframework.stereotype.Service;

/**
 * 좌석 하나 잡기 — 행사를 먼저 읽고({@link EventForSaleReader}) 선점을 잠근 트랜잭션에서 고친다({@link SeatHoldWriter}). 시간이 끝난 남의
 * 선점이 자리를 쥐고 있으면 풀고 다시 잡는다({@link OverdueSeatReclaimer}).
 */
@Service
public class HoldSeatService implements HoldSeatUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final OverdueSeatReclaimer overdueSeatReclaimer;
    private final Clock clock;

    HoldSeatService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, SeatHoldWriter seatHoldWriter,
            OverdueSeatReclaimer overdueSeatReclaimer, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.overdueSeatReclaimer = overdueSeatReclaimer;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult hold(HoldSeatCommand command) {
        long eventId = ownSeatHoldReader.read(command.account(), command.holdId()).eventId();
        EventForSale sale = eventForSaleReader.read(eventId);
        SeatHold hold = overdueSeatReclaimer.hold(eventId,
                () -> seatHoldWriter.holdSeat(sale, command.account().id(), command.holdId(), command.seatId()));
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
