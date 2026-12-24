package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.FoundBooking;
import com.ticketon.domain.account.EmailAddress;
import java.util.List;

/** 예매 찾기 — 읽기 전용 나가는 포트. 결제를 마친 예매 건만, 최근에 예매한 것부터 돌려준다. 변경의 새 결제는 넣지 않는다. */
public interface BookingSearchPort {

    /** @param lastDigits 예매번호 전체나 끝자리 */
    List<FoundBooking> findByNumberEndingWith(String lastDigits, int limit);

    List<FoundBooking> findByAudienceEmail(EmailAddress email, int limit);
}
