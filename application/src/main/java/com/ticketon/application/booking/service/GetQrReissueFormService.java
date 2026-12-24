package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetQrReissueFormUseCase;
import com.ticketon.application.booking.port.in.OwnBookingQuery;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 산 사람에게 재발행을 신청할 티켓을 보인다. */
@Service
public class GetQrReissueFormService implements GetQrReissueFormUseCase {

    private final OwnBookingReader ownBookingReader;
    private final QrReissueTickets qrReissueTickets;

    GetQrReissueFormService(OwnBookingReader ownBookingReader, QrReissueTickets qrReissueTickets) {
        this.ownBookingReader = ownBookingReader;
        this.qrReissueTickets = qrReissueTickets;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public QrReissueTicketsResult get(OwnBookingQuery query) {
        return qrReissueTickets.of(ownBookingReader.readPaid(query.account(), query.bookingId()));
    }
}
