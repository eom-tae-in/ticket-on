package com.ticketon.application.booking.service;

import com.ticketon.application.ticket.port.out.SessionChangeRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.ticket.DeductionExemptionCause;
import com.ticketon.domain.ticket.Ticket;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 결제창을 연 사이에 회차 시간이나 장소가 바뀐 표 — 바뀌기 전의 내용을 보고 결제했으므로 이미 산 사람과 같이 공제 면제를 붙인다(docs/04 "공제 면제"). 회차 줄을
 * 잠근 뒤, 티켓을 저장하기 전에 부른다.
 */
@Component
class ChangedWhilePaying {

    private static final String NOTICE = "결제하시는 동안 회차 시간이나 장소가 바뀌었습니다. 일시와 장소를 다시 확인해 주세요. 이 표는 공제 없이 취소하실 수 있습니다.\n\n";

    private final SessionChangeRepository sessionChangeRepository;

    ChangedWhilePaying(SessionChangeRepository sessionChangeRepository) {
        this.sessionChangeRepository = sessionChangeRepository;
    }

    /** @return 받은 티켓 그대로 */
    List<Ticket> exempt(Booking booking, List<Ticket> tickets) {
        sessionChangeRepository.causesSince(booking.sessionIds(), booking.requestedAt())
                .forEach(cause -> tickets.forEach(ticket -> ticket.exemptFromDeduction(cause)));
        return tickets;
    }

    /**
     * 완료 알림에 넣을 안내. 결제하는 사이 바뀐 것이 없으면 빈 글이다.
     *
     * @param replaced 예매 변경이면 바꾼 티켓 — 물려받은 면제는 이번에 바뀐 것이 아니다
     */
    static String noticeOf(List<Ticket> issued, List<Ticket> replaced) {
        Set<DeductionExemptionCause> causes = causesOf(issued);
        causes.removeAll(causesOf(replaced));
        return causes.isEmpty() ? "" : NOTICE;
    }

    private static Set<DeductionExemptionCause> causesOf(List<Ticket> tickets) {
        return tickets.stream().flatMap(ticket -> ticket.deductionExemptionCauses().stream()).collect(Collectors.toSet());
    }
}
