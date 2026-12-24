package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingPaymentResult;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.application.ticket.port.out.TicketRepository;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.SeatHoldStatus;
import com.ticketon.domain.payment.PaymentCancelRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.ticket.TicketCancellation;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketParentKind;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Component;

/** 결제의 결과를 저장하고 관객에게 알린다. 알림은 저장이 끝난 뒤에 보낸다 — 알림을 못 보내도 산 티켓은 그대로다. */
@Component
class PaymentOutcomes {

    private final BookingApprovalWriter approvalWriter;
    private final SeatHoldRepository seatHoldRepository;
    private final TicketRepository ticketRepository;
    private final PaymentGatewayPort paymentGatewayPort;
    private final EventForSaleReader eventForSaleReader;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final WebAddress webAddress;
    private final Clock clock;

    PaymentOutcomes(BookingApprovalWriter approvalWriter, SeatHoldRepository seatHoldRepository, TicketRepository ticketRepository,
            PaymentGatewayPort paymentGatewayPort, EventForSaleReader eventForSaleReader, SendNotificationUseCase sendNotificationUseCase, WebAddress webAddress, Clock clock) {
        this.approvalWriter = approvalWriter;
        this.seatHoldRepository = seatHoldRepository;
        this.ticketRepository = ticketRepository;
        this.paymentGatewayPort = paymentGatewayPort;
        this.eventForSaleReader = eventForSaleReader;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.webAddress = webAddress;
        this.clock = clock;
    }

    /** 승인됐다 — 티켓을 발급하고 예매 완료를 알린다. 자리를 확정할 수 없으면 전액 환불하고 사과한다(docs/06 "돈을 받았으면 좌석은 반드시 준다"). */
    BookingApprovalWriter.Settlement approved(Booking booking) {
        BookingApprovalWriter.Settlement settled;
        try {
            settled = approvalWriter.complete(booking);
        } catch (SeatsLostException _) {
            return refund(booking);
        }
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

    /** 결제 업체에서 이미 전액 환불된 결제다 — 환불한 뒤 저장하지 못하고 멈췄던 것이다. 티켓과 내역에 남기고 사과한다. */
    BookingApprovalWriter.Settlement refunded(Booking booking) {
        BookingApprovalWriter.Settlement settled = approvalWriter.recordPaymentErrorRefund(booking);
        if (settled.changed()) {
            sendNotificationUseCase.send(PaymentErrorRefundedNotice.of(eventForSaleReader.read(booking.eventId()), settled.booking()));
        }
        return settled;
    }

    /** 환불하지 못했으면 확인 필요로 남는다 — 맞추는 작업이 다시 환불한다. 멱등 키가 같아 두 번 돌려주지 않는다. */
    private BookingApprovalWriter.Settlement refund(Booking booking) {
        PaymentGatewayResult answer = paymentGatewayPort.cancel(new PaymentCancelRequest(booking.approvalRequest().orElseThrow().paymentKey(),
                booking.amount(), TicketCancellationReason.PAYMENT_ERROR_REFUND.label(), "payment-error-" + booking.number().value()));
        if (answer instanceof PaymentGatewayResult.Success) {
            return refunded(booking);
        }
        return new BookingApprovalWriter.Settlement(booking, seatHoldRepository.findById(booking.seatHoldId()).orElseThrow(), false, List.of());
    }

    BookingPaymentResult resultOf(BookingApprovalWriter.Settlement settled) {
        Booking booking = settled.booking();
        SeatHold hold = settled.hold();
        Instant now = clock.instant();
        boolean seatsHeld = holdsSeats(hold);
        Duration timeLeft = seatsHeld ? hold.timeLeftAt(now) : Duration.ZERO;
        return new BookingPaymentResult(booking.id().orElseThrow(), booking.seatHoldId(),
                eventForSaleReader.read(booking.eventId()).event().publicAddress().value(), booking.status(), isRefundedForError(booking),
                booking.failure().map(BookingPaymentFailure::message).orElse(null), seatsHeld, timeLeft.toSeconds());
    }

    private boolean isRefundedForError(Booking booking) {
        return booking.status() == BookingPaymentStatus.PAID
                && ticketRepository.findByParent(TicketParentKind.BOOKING, booking.id().orElseThrow()).stream()
                .allMatch(ticket -> ticket.cancellation().map(TicketCancellation::reason)
                        .filter(TicketCancellationReason.PAYMENT_ERROR_REFUND::equals).isPresent());
    }

    private static boolean holdsSeats(SeatHold hold) {
        return hold.status() == SeatHoldStatus.ACTIVE;
    }
}
