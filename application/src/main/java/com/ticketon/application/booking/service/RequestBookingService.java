package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.RequestBookingCommand;
import com.ticketon.application.booking.port.in.RequestBookingResult;
import com.ticketon.application.booking.port.in.RequestBookingUseCase;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.SeatHold;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

/** 결제 요청 — 행사를 먼저 읽고({@link EventForSaleReader}) 선점을 잠근 트랜잭션에서 예매 건을 만든다({@link BookingWriter}). */
@Service
public class RequestBookingService implements RequestBookingUseCase {

    /** 결제 업체가 받는 주문명 길이. */
    private static final int ORDER_NAME_MAXIMUM_LENGTH = 100;

    private final OwnSeatHoldReader ownSeatHoldReader;
    private final EventForSaleReader eventForSaleReader;
    private final BookingWriter bookingWriter;
    private final Clock clock;

    RequestBookingService(OwnSeatHoldReader ownSeatHoldReader, EventForSaleReader eventForSaleReader, BookingWriter bookingWriter,
            Clock clock) {
        this.ownSeatHoldReader = ownSeatHoldReader;
        this.eventForSaleReader = eventForSaleReader;
        this.bookingWriter = bookingWriter;
        this.clock = clock;
    }

    @Override
    public RequestBookingResult request(RequestBookingCommand command) {
        SeatHold hold = ownSeatHoldReader.readForNewBooking(command.account(), command.holdId());
        EventForSale sale = eventForSaleReader.read(hold.eventId());
        BookingWriter.OpenedPayment opened = bookingWriter.request(sale, command);
        return resultOf(sale, opened, "매", clock.instant());
    }

    /** @param unit 주문명 끝에 붙는 말 — 새 예매는 "매", 변경은 "매 변경" */
    static RequestBookingResult resultOf(EventForSale sale, BookingWriter.OpenedPayment opened, String unit, Instant now) {
        Booking booking = opened.booking();
        return new RequestBookingResult(booking.number().value(), booking.amount().won(), orderName(sale, booking, unit),
                opened.hold().timeLeftAt(now).toSeconds());
    }

    /** "열두달 정기공연 2매" — 결제창과 카드사 안내에 보인다. */
    private static String orderName(EventForSale sale, Booking booking, String unit) {
        String count = " " + booking.tickets().size() + unit;
        String title = sale.event().basicInformation().title().value();
        int room = ORDER_NAME_MAXIMUM_LENGTH - count.length();
        return (title.length() <= room ? title : title.substring(0, room)) + count;
    }
}
