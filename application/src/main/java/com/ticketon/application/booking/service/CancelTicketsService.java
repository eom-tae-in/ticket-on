package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.CancelTicketsCommand;
import com.ticketon.application.booking.port.in.CancelTicketsResult;
import com.ticketon.application.booking.port.in.CancelTicketsResult.CancelledBooking;
import com.ticketon.application.booking.port.in.CancelTicketsUseCase;
import com.ticketon.application.booking.service.TicketCancellationWriter.CancelledTickets;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import java.util.List;
import org.springframework.stereotype.Service;

/** 관객의 취소 — 취소를 저장하고({@link TicketCancellationWriter}), 예매 건마다 환불을 요청하고({@link RefundSender}), 알린다. */
@Service
public class CancelTicketsService implements CancelTicketsUseCase {

    private final EventForSaleReader eventForSaleReader;
    private final TicketCancellationWriter cancellationWriter;
    private final RefundSender refundSender;
    private final SendNotificationUseCase sendNotificationUseCase;

    CancelTicketsService(EventForSaleReader eventForSaleReader, TicketCancellationWriter cancellationWriter, RefundSender refundSender,
            SendNotificationUseCase sendNotificationUseCase) {
        this.eventForSaleReader = eventForSaleReader;
        this.cancellationWriter = cancellationWriter;
        this.refundSender = refundSender;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    public CancelTicketsResult cancel(CancelTicketsCommand command) {
        EventForSale sale = eventForSaleReader.read(command.publicAddress());
        List<CancelledTickets> cancelled = cancellationWriter.cancelByAudience(sale, command);
        cancelled.forEach(booking -> booking.refunds().forEach(refundSender::send));
        cancelled.forEach(booking -> sendNotificationUseCase.send(TicketsCancelledNotice.of(sale, booking)));
        return new CancelTicketsResult(cancelled.stream()
                .map(booking -> new CancelledBooking(booking.booking().id().orElseThrow(), booking.booking().number().shown(),
                        booking.tickets().size(), booking.refundAmount().won(), booking.compensation().won()))
                .toList());
    }
}
