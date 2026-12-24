package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.out.BookingRepository;
import com.ticketon.application.pricing.port.out.CouponRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingPaymentFailure;
import com.ticketon.domain.booking.BookingPaymentStatus;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.error.ConflictException;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 선점에 딸린, 끝나지 않은 예매 건을 정리한다. <b>승인을 요청한 예매 건(확인 필요)은 여기서 끝내지 않는다</b> — 돈이 빠져나갔을 수 있다. 부르는 흐름이
 * 선점 줄을 잠근 트랜잭션 안에서 돈다.
 */
@Component
class UnsettledBookings {

    private final BookingRepository bookingRepository;
    private final CouponRepository couponRepository;

    UnsettledBookings(BookingRepository bookingRepository, CouponRepository couponRepository) {
        this.bookingRepository = bookingRepository;
        this.couponRepository = couponRepository;
    }

    /**
     * 다시 결제하려 한다 — 앞의 결제 대기 예매 건을 끝낸다.
     *
     * @throws ConflictException 앞의 결제 결과를 아직 모르면({@link BookingErrorCode#PAYMENT_BEING_CONFIRMED})
     */
    void closeForRestart(SeatHold hold, Instant now) {
        if (!close(hold, BookingPaymentFailure.RESTARTED, now)) {
            throw new ConflictException(BookingErrorCode.PAYMENT_BEING_CONFIRMED, "선점 " + hold.id().orElseThrow());
        }
    }

    /**
     * 결제창을 열고 돌아오지 않았다 — 결제 대기 예매 건을 끝낸다.
     *
     * @return 선점을 풀어도 되는지. 결제 결과를 아직 모르면 false
     */
    boolean abandon(SeatHold hold, Instant now) {
        return close(hold, BookingPaymentFailure.ABANDONED, now);
    }

    /** 실패로 끝내고 쓴 쿠폰을 돌려준다. 예매 건은 부르는 쪽이 잠갔다. */
    void fail(Booking booking, BookingPaymentFailure failure, Instant now) {
        booking.fail(failure);
        bookingRepository.update(booking);
        couponRepository.returnUse(booking.id().orElseThrow(), now);
    }

    private boolean close(SeatHold hold, BookingPaymentFailure failure, Instant now) {
        Optional<Booking> unsettled = bookingRepository.findUnsettledByHoldForUpdate(hold.id().orElseThrow());
        if (unsettled.isEmpty()) {
            return true;
        }
        if (unsettled.get().status() == BookingPaymentStatus.NEEDS_CONFIRMATION) {
            return false;
        }
        fail(unsettled.get(), failure, now);
        return true;
    }
}
