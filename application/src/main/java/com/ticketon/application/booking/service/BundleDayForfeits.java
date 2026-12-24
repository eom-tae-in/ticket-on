package com.ticketon.application.booking.service;

import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.domain.booking.Booking;
import com.ticketon.domain.booking.BundleDayForfeitJudge;
import com.ticketon.domain.error.ErrorCode;
import com.ticketon.domain.event.PerformerChange;
import com.ticketon.domain.ticket.Ticket;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 묶음권의 어느 날을 지금 포기할 수 있는지 — 예매 내역, 포기 화면, 포기가 같은 판정을 쓴다. */
@Component
class BundleDayForfeits {

    private final PerformerChangeRepository performerChangeRepository;

    BundleDayForfeits(PerformerChangeRepository performerChangeRepository) {
        this.performerChangeRepository = performerChangeRepository;
    }

    /** @param enteredSessionIds 티켓마다 입장한 회차({@link EnteredTickets}) */
    OfEvent of(EventForSale sale, Map<Long, Set<Long>> enteredSessionIds) {
        return new OfEvent(new BundleDayForfeitJudge(sale.schedule(), performerChangeRepository.findByEvent(sale.eventId())), enteredSessionIds);
    }

    /** 한 행사의 판정. 묶음권은 바꿀 수 없어 산 시각은 늘 처음 예매한 때다. */
    record OfEvent(BundleDayForfeitJudge judge, Map<Long, Set<Long>> enteredSessionIds) {

        /** 지금 포기할 수 있는 회차 — 티켓이 가리키는 순서대로. */
        List<Long> openSessionIds(Ticket ticket, Booking booking, Instant at) {
            return ticket.sessionIds().stream().filter(sessionId -> refusalOf(ticket, booking, sessionId, at).isEmpty()).toList();
        }

        Optional<ErrorCode> refusalOf(Ticket ticket, Booking booking, long sessionId, Instant at) {
            boolean entered = enteredSessionIds.getOrDefault(ticket.id().orElseThrow(), Set.of()).contains(sessionId);
            return judge.refusalOf(ticket, sessionId, booking.paidAt().orElseThrow(), entered, at);
        }

        List<PerformerChange> changesOf(Ticket ticket, Booking booking, long sessionId) {
            return judge.changesOf(ticket, sessionId, booking.paidAt().orElseThrow());
        }
    }
}
