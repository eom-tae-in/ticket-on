package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetQrReissueTicketsUseCase;
import com.ticketon.application.booking.port.in.QrReissueTicketsResult;
import com.ticketon.application.booking.port.out.BookingRepository;
import org.springframework.stereotype.Service;

/** 부르는 쪽의 트랜잭션에서 읽는다 — 관리자가 방금 바꾼 것까지 보인다. */
@Service
public class GetQrReissueTicketsService implements GetQrReissueTicketsUseCase {

    private final BookingRepository bookingRepository;
    private final QrReissueTickets qrReissueTickets;

    GetQrReissueTicketsService(BookingRepository bookingRepository, QrReissueTickets qrReissueTickets) {
        this.bookingRepository = bookingRepository;
        this.qrReissueTickets = qrReissueTickets;
    }

    @Override
    public QrReissueTicketsResult get(long bookingId) {
        return qrReissueTickets.of(bookingRepository.findById(bookingId).orElseThrow());
    }
}
