package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.BookingPaymentResult;
import com.ticketon.application.booking.port.in.ReportPaymentFailureCommand;
import com.ticketon.application.booking.port.in.ReportPaymentFailureUseCase;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.SeatHold;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * 결제창 실패. <b>승인을 요청하지 않은 예매 건만 바꾼다</b> — 승인을 요청한 뒤에는 화면이 전한 실패를 믿지 않고 결제 업체의 답으로만 끝낸다.
 */
@Service
public class ReportPaymentFailureService implements ReportPaymentFailureUseCase {

    /** 관객이 결제창을 닫았다 — 실패가 아니라 중단이다. */
    private static final Set<String> CLOSED_BY_AUDIENCE = Set.of("PAY_PROCESS_CANCELED", "USER_CANCEL");

    private final OwnBookingReader ownBookingReader;
    private final SeatHoldRepository seatHoldRepository;
    private final PaymentOutcomes paymentOutcomes;

    ReportPaymentFailureService(OwnBookingReader ownBookingReader, SeatHoldRepository seatHoldRepository, PaymentOutcomes paymentOutcomes) {
        this.ownBookingReader = ownBookingReader;
        this.seatHoldRepository = seatHoldRepository;
        this.paymentOutcomes = paymentOutcomes;
    }

    @Override
    public BookingPaymentResult report(ReportPaymentFailureCommand command) {
        Booking booking = ownBookingReader.readByNumber(command.account(), command.bookingNumber());
        if (booking.status() != BookingPaymentStatus.AWAITING_PAYMENT || CLOSED_BY_AUDIENCE.contains(command.code())) {
            SeatHold hold = seatHoldRepository.findById(booking.seatHoldId()).orElseThrow();
            return paymentOutcomes.resultOf(new BookingApprovalWriter.Settlement(booking, hold, false, List.of()));
        }
        return paymentOutcomes.resultOf(paymentOutcomes.failed(booking, new BookingPaymentFailure(command.code(), command.message())));
    }
}
