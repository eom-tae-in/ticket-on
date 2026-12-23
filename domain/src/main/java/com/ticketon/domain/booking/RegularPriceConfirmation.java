package com.ticketon.domain.booking;

/**
 * 조기예매가 마감된 티켓을 정가로 진행할지 관객에게 물었는지 — "조기예매가 방금 마감되었습니다. 정가 50,000원으로 진행하시겠습니까? [계속] [좌석
 * 취소]"(docs/05 "31번째 사람").
 * <p>
 * 이 상수 이름은 저장소에 그대로 남으므로 바꾸지 않는다.
 */
public enum RegularPriceConfirmation {

    /** 물을 것이 없다 — 조기예매 몫을 받았거나, 닿는 조기예매가 처음부터 없었다. */
    NOT_NEEDED,

    /** 묻고 답을 기다린다 — 좌석은 잡았지만 결제로 갈 수 없다. */
    AWAITING,

    /** 관객이 [계속]을 눌렀다. */
    CONFIRMED
}
