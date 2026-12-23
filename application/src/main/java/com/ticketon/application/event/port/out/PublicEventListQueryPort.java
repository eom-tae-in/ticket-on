package com.ticketon.application.event.port.out;

import com.ticketon.application.event.query.PublicEventListCondition;
import com.ticketon.application.event.query.PublicEventPage;
import java.time.Instant;

/** 공개 행사 목록 조회 — 나가는 포트(docs/13 "목록 화면"). */
public interface PublicEventListQueryPort {

    /**
     * 누구에게나 보이는 행사 — 공개 수준이 '공개'이고, 판매 대기 · 판매 중 · 판매 중단이면서, 아직 예매할 수 있는 회차가 남은 행사.
     * <p>
     * 남은 회차는 저장된 상태가 아니라 지금 시각으로 본다. 상태를 옮기는 작업이 아직 돌지 않았어도 예매가 끝난 행사는 나오지 않는다.
     *
     * @param offset 건너뛸 수 (0 이상)
     * @param limit  가져올 수 (1 이상)
     */
    PublicEventPage find(PublicEventListCondition condition, Instant now, int offset, int limit);
}
