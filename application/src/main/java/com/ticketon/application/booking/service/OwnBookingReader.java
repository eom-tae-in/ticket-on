package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingNumber;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.error.NotFoundException;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** 그 관객의 예매 건을 읽는다. 다른 관객의 것은 없는 것과 같게 답한다. 잠그지 않는다. */
@Component
class OwnBookingReader {

    private final BookingRepository bookingRepository;

    OwnBookingReader(BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
    }

    /** @throws NotFoundException 없거나 다른 관객의 것이거나 결제를 마치지 않았거나 변경의 새 결제면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    Booking readPaid(AccountRef account, long bookingId) {
        return bookingRepository.findById(bookingId)
                .filter(booking -> booking.audienceAccountId() == account.id() && booking.status() == BookingPaymentStatus.PAID
                        && booking.replacement().isEmpty())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND, "예매 건 " + bookingId + ", 계정 " + account.id()));
    }

    /** @throws NotFoundException 없거나 다른 관객의 예매 건이면({@link BookingErrorCode#BOOKING_NOT_FOUND}) */
    Booking readByNumber(AccountRef account, String number) {
        Optional<Booking> found = BookingNumber.isValid(number) ? bookingRepository.findByNumber(new BookingNumber(number)) : Optional.empty();
        return found.filter(booking -> booking.audienceAccountId() == account.id())
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.BOOKING_NOT_FOUND, "예매번호 조회, 계정 " + account.id()));
    }
}
