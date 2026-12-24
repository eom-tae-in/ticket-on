package com.ticketon.application.booking.port.out;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** 예매 기록과 관객의 연결 끊기 — 나가는 포트. */
public interface BookerSeparationRepository {

    /** 아직 관객과 이어진 예매가 있고, 이 날짜나 그 전에 열린 회차 날짜가 있는 행사. */
    List<Long> findEventIdsWithLinkedBookers(LocalDate anySessionOnOrBefore);

    /**
     * 그 행사의 예매가 관객 대신 이름 없는 빈 계정을 가리키게 한다. 같은 사람의 예매는 같은 빈 계정으로 모여 예매자 수가 그대로다. 다른 행사와는
     * 이어지지 않는다.
     */
    void separateBookers(long eventId, Instant now);
}
