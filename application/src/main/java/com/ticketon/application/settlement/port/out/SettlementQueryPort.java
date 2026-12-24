package com.ticketon.application.settlement.port.out;

import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.application.settlement.query.SettlementDeduction;
import com.ticketon.application.settlement.query.SettlementTotals;
import com.ticketon.application.settlement.query.ZoneSales;
import java.util.List;
import java.util.Optional;

/** 정산 화면 조회 — 결제 내역(payment_history_entry)을 더한다. */
public interface SettlementQueryPort {

    SettlementTotals totalsOf(long eventId);

    /** 배상과 지연 환급. 까닭마다 한 줄이다. */
    List<SettlementDeduction> deductionsOf(long eventId);

    /** 회차 시작 순, 그 안에서 구역 순. */
    List<ZoneSales> salesOf(long eventId);

    /** 정산을 마치지 않은 끝난 행사 전부. 끝난 날 순. */
    List<ClosedEvent> findUnsettled();

    /** 끝난 행사 하나. 정산을 마친 행사도 준다. */
    Optional<ClosedEvent> findClosed(long eventId);
}
