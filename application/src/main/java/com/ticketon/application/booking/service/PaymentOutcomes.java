package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingPaymentResult;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** 결제의 결과를 저장하고 관객에게 알린다. 알림은 저장이 끝난 뒤에 보낸다 — 알림을 못 보내도 산 티켓은 그대로다. */
@Component
class PaymentOutcomes {

    private final BookingApprovalWriter approvalWriter;
    private final EventForSaleReader eventForSaleReader;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final WebAddress webAddress;
    private final Clock clock;

    PaymentOutcomes(BookingApprovalWriter approvalWriter, EventForSaleReader eventForSaleReader,
            SendNotificationUseCase sendNotificationUseCase, WebAddress webAddress, Clock clock) {
        this.approvalWriter = approvalWriter;
        this.eventForSaleReader = eventForSaleReader;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    /** 승인됐다 — 티켓을 발급하고 예매 완료를 알린다. */
    BookingApprovalWriter.Settlement approved(Booking booking) {
        BookingApprovalWriter.Settlement settled = approvalWriter.complete(booking);
        if (settled.changed()) {
            EventForSale sale = eventForSaleReader.read(booking.eventId());
            sendNotificationUseCase.send(BookingCompletedNotice.of(sale, settled.booking(), settled.tickets(), webAddress));
        }
        return settled;
    }

    /** 결제하지 못했다 — 자리를 지키고 결제 실패를 알린다. */
    BookingApprovalWriter.Settlement failed(Booking booking, BookingPaymentFailure failure) {
        BookingApprovalWriter.Settlement settled = approvalWriter.fail(booking, failure);
        if (settled.changed()) {
            EventForSale sale = eventForSaleReader.read(booking.eventId());
            sendNotificationUseCase.send(PaymentFailedNotice.of(sale, settled.booking(), failure, holdsSeats(settled.hold())));
        }
        return settled;
    }

    BookingPaymentResult resultOf(BookingApprovalWriter.Settlement settled) {
        Booking booking = settled.booking();
        SeatHold hold = settled.hold();
        Instant now = clock.instant();
        boolean seatsHeld = holdsSeats(hold);
        Duration timeLeft = seatsHeld ? hold.timeLeftAt(now) : Duration.ZERO;
        return new BookingPaymentResult(booking.id().orElseThrow(), booking.seatHoldId(),
                eventForSaleReader.read(booking.eventId()).event().publicAddress().value(), booking.status(),
                booking.failure().map(BookingPaymentFailure::message).orElse(null), seatsHeld, timeLeft.toSeconds());
    }

    private static boolean holdsSeats(SeatHold hold) {
        return hold.status() == SeatHoldStatus.ACTIVE;
    }
}
