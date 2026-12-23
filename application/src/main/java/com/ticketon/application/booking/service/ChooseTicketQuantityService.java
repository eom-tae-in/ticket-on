package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ChooseTicketQuantityCommand;
import com.ticketon.application.booking.port.in.ChooseTicketQuantityUseCase;
import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 수량형 매수 정하기 — 행사를 먼저 읽고({@link EventForSaleReader}) 선점을 잠근 트랜잭션에서 고친다({@link SeatHoldWriter}). */
@Service
public class ChooseTicketQuantityService implements ChooseTicketQuantityUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final Clock clock;

    ChooseTicketQuantityService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, SeatHoldWriter seatHoldWriter, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult choose(ChooseTicketQuantityCommand command) {
        long eventId = ownSeatHoldReader.read(command.account(), command.holdId()).eventId();
        EventForSale sale = eventForSaleReader.read(eventId);
        SeatHold hold = seatHoldWriter.chooseQuantity(sale, command.account().id(), command.holdId(), command.zoneId(),
                command.count());
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
