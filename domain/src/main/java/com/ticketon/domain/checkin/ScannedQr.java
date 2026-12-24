package com.ticketon.domain.checkin;

import com.ticketon.domain.ticket.Ticket;
import java.util.List;
import java.util.Objects;

/** 찍은 QR로 찾은 것. 수동 검색으로 고른 티켓도 {@link Found}로 판정해, 검표 수단이 달라도 결과가 같다. */
public sealed interface ScannedQr {

    /** 우리가 낸 적 없는 값. */
    record Unknown() implements ScannedQr {
    }

    /** 재발행하기 전의 열쇠. */
    record Reissued() implements ScannedQr {
    }

    /**
     * 지금 쓰는 열쇠의 티켓.
     *
     * @param eventId     티켓의 행사
     * @param pastEntries 이 티켓의 입장 기록 — 이른 것부터
     */
    record Found(Ticket ticket, long eventId, List<PastEntry> pastEntries) implements ScannedQr {

        public Found {
            Objects.requireNonNull(ticket, "ticket");
            pastEntries = List.copyOf(pastEntries);
        }
    }
}
