package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.SeatHoldResult;
import com.ticketon.application.booking.port.in.StartSeatHoldCommand;
import com.ticketon.application.booking.port.in.StartSeatHoldUseCase;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.event.EventErrorCode;
import java.time.Clock;
import org.springframework.stereotype.Service;

/** 선점 시작 — 행사를 먼저 읽고({@link EventForSaleReader}) 관객 계정을 잠근 트랜잭션에서 만든다({@link SeatHoldWriter#start}). */
@Service
public class StartSeatHoldService implements StartSeatHoldUseCase {

    private final EventForSaleReader eventForSaleReader;
    private final SeatHoldWriter seatHoldWriter;
    private final Clock clock;

    StartSeatHoldService(EventForSaleReader eventForSaleReader, SeatHoldWriter seatHoldWriter, Clock clock) {
        this.eventForSaleReader = eventForSaleReader;
        this.seatHoldWriter = seatHoldWriter;
        this.clock = clock;
    }

    @Override
    public SeatHoldResult start(StartSeatHoldCommand command) {
        EventForSale sale = eventForSaleReader.read(command.publicAddress());
        if (!sale.event().visibility().isViewableWith(command.viewingPass())) {
            throw new PermissionDeniedException(EventErrorCode.EVENT_PASSWORD_NEEDED, "행사 " + sale.eventId());
        }
        SeatHold hold = seatHoldWriter.start(sale, command.account().id(), sale.selection(command.sessionIds(), command.bundleProductId()));
        return SeatHoldResults.of(hold, sale.event(), clock.instant());
    }
}
