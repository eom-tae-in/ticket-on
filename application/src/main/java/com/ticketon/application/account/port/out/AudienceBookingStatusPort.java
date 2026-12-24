package com.ticketon.application.account.port.out;

import java.time.Instant;

/** 관객이 탈퇴해도 되는 예매 상태인지 — 나가는 포트. 계정은 예매와 티켓을 모르므로 이것으로 묻는다. */
public interface AudienceBookingStatusPort {

    /** 가리키는 회차가 하나라도 아직 끝나지 않은 유효한 티켓의 수. 취소된 회차와 포기한 날은 세지 않는다. */
    int countUpcomingTickets(long audienceAccountId, Instant now);

    /** 결제 결과를 아직 모르는 예매가 있는지. */
    boolean hasUnsettledPayment(long audienceAccountId);
}
