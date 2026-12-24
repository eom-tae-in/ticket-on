package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.ForfeitBundleDayCommand;
import com.ticketon.application.booking.port.in.ForfeitBundleDayUseCase;
import com.ticketon.application.booking.service.BundleDayForfeitWriter.ForfeitedDay;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.domain.booking.Booking;
import org.springframework.stereotype.Service;

/** 묶음권 하루 포기 — 포기를 저장하고({@link BundleDayForfeitWriter}), 그날 몫의 환불을 요청하고({@link RefundSender}), 알린다. */
@Service
public class ForfeitBundleDayService implements ForfeitBundleDayUseCase {

    private final OwnBookingReader ownBookingReader;
    private final EventForSaleReader eventForSaleReader;
    private final BundleDayForfeitWriter bundleDayForfeitWriter;
    private final RefundSender refundSender;
    private final SendNotificationUseCase sendNotificationUseCase;

    ForfeitBundleDayService(OwnBookingReader ownBookingReader, EventForSaleReader eventForSaleReader,
            BundleDayForfeitWriter bundleDayForfeitWriter, RefundSender refundSender, SendNotificationUseCase sendNotificationUseCase) {
        this.ownBookingReader = ownBookingReader;
        this.eventForSaleReader = eventForSaleReader;
        this.bundleDayForfeitWriter = bundleDayForfeitWriter;
        this.refundSender = refundSender;
        this.sendNotificationUseCase = sendNotificationUseCase;
    }

    @Override
    public void forfeit(ForfeitBundleDayCommand command) {
        Booking booking = ownBookingReader.readByTicket(command.account(), command.ticketId()).booking();
        EventForSale sale = eventForSaleReader.read(booking.eventId());
        ForfeitedDay forfeited = bundleDayForfeitWriter.forfeit(sale, booking.id().orElseThrow(), command);
        forfeited.refunds().forEach(refundSender::send);
        sendNotificationUseCase.send(BundleDayForfeitedNotice.of(sale, booking, forfeited));
    }
}
