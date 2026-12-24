package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.checkin.ManualSearchStep;
import java.util.List;
import java.util.Objects;

/** 수동 검색 결과. 찾은 한 사람의 표만 담는다. 이름과 전화번호는 없다. */
public record ManualSearchResult(ManualSearchStep step, List<FoundTicket> tickets) {

    public ManualSearchResult {
        Objects.requireNonNull(step, "step");
        tickets = List.copyOf(tickets);
    }

    /**
     * 찾은 표 한 장.
     *
     * @param entered 보이는 회차에 이미 들어갔는지 — 넉 장 중 어디까지 처리했는지 알아본다
     */
    public record FoundTicket(long ticketId, String ticketNumber, String headline, String detail, boolean entered) {
    }
}
