package com.ticketon.application.settlement.port.out;

import com.ticketon.application.settlement.query.UnsettledEvent;
import com.ticketon.domain.pricing.Money;
import java.util.List;

/** 주최자를 닫을 수 있는지 볼 재료 — 나가는 포트, 읽기 전용(docs/01 "탈퇴와 주최자 닫기"). */
public interface OrganizerClosingQueryPort {

    /** 판매를 시작했는데 정산이 끝나지 않은 행사, 먼저 만든 순서. 작성 중인 행사와 삭제한 행사는 세지 않는다. */
    List<UnsettledEvent> unsettledEventsOf(long organizerId);

    /** 내지 않은 미수금의 합. 없으면 0원. */
    Money openReceivableOf(long organizerId);
}
