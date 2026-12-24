package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.OrganizerEventToSuspend;
import java.util.List;

/** 정지할 때 고르는 주최자의 행사 — 읽기 전용 나가는 포트. */
public interface OrganizerEventQueryPort {

    /** 판매를 시작했고 정산하지 않은 행사 — 진행 중인 것부터, 그 안에서 최근에 만든 것부터. 취소한 행사는 뺀다. */
    List<OrganizerEventToSuspend> findToSuspend(long organizerId);

    /** 정지로 판매를 멈춰 둔 행사 — id 순서. */
    List<Long> findHeldBySuspension(long organizerId);
}
