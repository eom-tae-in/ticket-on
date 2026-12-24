package com.ticketon.application.booking.service;

import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.event.SeatLabel;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/** 예매 알림에 함께 쓰는 글 — 행사 이름, 일시, 자리, 금액. */
final class BookingNoticeText {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy년 M월 d일(E)", Locale.KOREAN);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private BookingNoticeText() {
    }

    static String eventTitleOf(EventForSale sale) {
        return sale.event().basicInformation().title().value();
    }

    /** "2027년 5월 8일(토) 19:00". 묶음권은 날짜마다 쉼표로 잇고, 종일형은 날짜만 쓴다. */
    static String datesOf(EventForSale sale, Booking booking) {
        return booking.tickets().getFirst().sessions().stream()
                .map(session -> dateOf(sale, session.sessionId()))
                .collect(Collectors.joining(", "));
    }

    private static String dateOf(EventForSale sale, long sessionId) {
        LocalDate date = sale.schedule().dateOf(sessionId).date();
        return DATE.format(date) + sale.schedule().session(sessionId).time().map(time -> " " + TIME.format(time.startTime())).orElse("");
    }

    /** "R석 4열 5번, R석 4열 6번". */
    static String placesOf(EventForSale sale, List<Ticket> tickets) {
        return tickets.stream()
                .map(ticket -> {
                    Optional<SeatLabel> seat = ticket.seatId().isPresent()
                            ? Optional.of(sale.floorPlan().labelOf(ticket.seatId().getAsLong())) : Optional.empty();
                    return ticket.label(sale.floorPlan().zone(ticket.zoneId()).name(), seat).value();
                })
                .collect(Collectors.joining(", "));
    }

    static String won(Money amount) {
        return "%,d원".formatted(amount.won());
    }
}
