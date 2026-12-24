package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.RequestBookingChangeCommand;
import com.ticketon.application.booking.port.in.RequestBookingChangeUseCase;
import com.ticketon.application.booking.port.in.RequestBookingResult;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 변경 확정 — 행사를 먼저 읽고 선점과 예매 건을 잠근 트랜잭션에서 새 결제를 만든다({@link ChangeRequestWriter}). */
@Service
public class RequestBookingChangeService implements RequestBookingChangeUseCase {

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final ChangeRequestWriter changeRequestWriter;
    private final Clock clock;

    RequestBookingChangeService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader,
            ChangeRequestWriter changeRequestWriter, Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.changeRequestWriter = changeRequestWriter;
        this.clock = clock;
    }

    @Override
    public RequestBookingResult request(RequestBookingChangeCommand command) {
        SeatHold hold = ownSeatHoldReader.read(command.account(), command.holdId());
        EventForSale sale = eventForSaleReader.read(hold.eventId());
        return RequestBookingService.resultOf(sale, changeRequestWriter.request(sale, command), "매 변경", clock.instant());
    }
}
