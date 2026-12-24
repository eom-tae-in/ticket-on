package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ApproveBookingPaymentCommand;
import com.ticketon.application.booking.port.in.ApproveBookingPaymentUseCase;
import com.ticketon.application.booking.port.in.BookingPaymentResult;
import com.ticketon.application.payment.port.out.PaymentGatewayPort;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.payment.GatewayPayment;
import com.ticketon.domain.payment.PaymentApprovalRequest;
import com.ticketon.domain.payment.PaymentGatewayResult;
import com.ticketon.domain.pricing.Money;
import org.springframework.stereotype.Service;

/** 결제 승인 — 요청한다고 저장하고, 결제 업체에 승인을 요청하고, 답을 저장한다({@link BookingApprovalWriter}). 답이 없으면 확인 필요로 남긴다. */
@Service
public class ApproveBookingPaymentService implements ApproveBookingPaymentUseCase {

    private final OwnBookingReader ownBookingReader;
    private final BookingApprovalWriter approvalWriter;
    private final PaymentGatewayPort paymentGatewayPort;
    private final PaymentOutcomes paymentOutcomes;

    ApproveBookingPaymentService(OwnBookingReader ownBookingReader, BookingApprovalWriter approvalWriter,
            PaymentGatewayPort paymentGatewayPort, PaymentOutcomes paymentOutcomes) {
        this.ownBookingReader = ownBookingReader;
        this.approvalWriter = approvalWriter;
        this.paymentGatewayPort = paymentGatewayPort;
        this.paymentOutcomes = paymentOutcomes;
    }

    @Override
    public BookingPaymentResult approve(ApproveBookingPaymentCommand command) {
        Booking found = ownBookingReader.readByNumber(command.account(), command.bookingNumber());
        BookingApprovalWriter.Settlement requested = approvalWriter.requestApproval(found, command.paymentKey(), Money.of(command.amount()));
        if (!requested.changed()) {
            return paymentOutcomes.resultOf(requested);
        }
        Booking booking = requested.booking();
        PaymentGatewayResult answer = paymentGatewayPort.approve(
                new PaymentApprovalRequest(command.paymentKey(), booking.number().value(), booking.amount()));
        return paymentOutcomes.resultOf(switch (answer) {
            case PaymentGatewayResult.Success(GatewayPayment payment) when payment.isApprovedFor(booking.amount()) ->
                    paymentOutcomes.approved(booking);
            case PaymentGatewayResult.Failure failure ->
                    paymentOutcomes.failed(booking, new BookingPaymentFailure(failure.code(), failure.message()));
            case PaymentGatewayResult.Success _, PaymentGatewayResult.NoResponse _ -> requested;
        });
    }
}
