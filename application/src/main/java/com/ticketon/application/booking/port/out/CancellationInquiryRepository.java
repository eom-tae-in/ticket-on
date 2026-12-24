package com.ticketon.application.booking.port.out;

import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.CancellationInquiry;
import java.util.Optional;

/** 대신 취소 문의 저장소 — 나가는 포트. */
public interface CancellationInquiryRepository {

    /**
     * @return id가 붙은 문의
     * @throws com.ticketon.domain.error.ConflictException 그 예매 건에 기다리는 문의가 이미 있으면
     *                                                     ({@link BookingErrorCode#CANCELLATION_INQUIRY_ALREADY_WAITING})
     */
    CancellationInquiry add(CancellationInquiry newInquiry);

    Optional<CancellationInquiry> findById(long id);

    Optional<CancellationInquiry> findByIdForUpdate(long id);

    /** 그 예매 건에서 기다리는 문의. 많아야 하나다. */
    Optional<CancellationInquiry> findWaitingByBooking(long bookingId);

    /** 처리 결과를 쓴다. */
    void update(CancellationInquiry closedInquiry);
}
