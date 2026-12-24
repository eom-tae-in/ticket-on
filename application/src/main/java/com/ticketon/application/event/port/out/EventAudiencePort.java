package com.ticketon.application.event.port.out;

import java.util.List;

/** 행사의 예매자 — 나가는 포트. 티켓과 예매는 행사보다 위 층이 가져, 행사는 이 포트로만 묻는다. 초대권 받은 사람은 예매자가 아니다. */
public interface EventAudiencePort {

    /** 취소되지 않은 예매 티켓이 있는 관객 계정 id — 겹치지 않게, id 차례. */
    List<Long> findAudienceWithTickets(long eventId);

    /** 그 블록에 취소되지 않은 예매 티켓의 좌석이 있는지. */
    boolean hasSoldSeat(long eventId, long blockId);
}
