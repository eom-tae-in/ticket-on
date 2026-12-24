package com.ticketon.application.invitation.service;

import com.ticketon.application.inventory.port.out.InventoryRepository;
import com.ticketon.domain.event.SessionStatus;
import com.ticketon.domain.inventory.EventInventory;
import com.ticketon.domain.inventory.QuantityZoneStock;
import com.ticketon.domain.inventory.SeatStock;
import com.ticketon.domain.ticket.Ticket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 초대권 티켓을 재고에 걸고 푼다 — 어느 자리에 걸 수 있는지와 회수하면 어디로 돌아가는지는 재고({@link SeatStock},
 * {@link QuantityZoneStock})가 정한다. 행사 줄을 잠근 뒤 부르는 유스케이스의 트랜잭션 안에서 돈다.
 */
@Component
class InvitationStock {

    private final InventoryRepository inventoryRepository;

    InvitationStock(InventoryRepository inventoryRepository) {
        this.inventoryRepository = inventoryRepository;
    }

    /** 티켓마다 가리키는 회차의 자리에 건다. 한 자리라도 걸 수 없으면 던진다 — 부르는 트랜잭션이 모두 되돌린다. */
    void issue(long eventId, List<Ticket> tickets, Map<Long, SessionStatus> statuses) {
        change(eventId, tickets, (stock, ticket) -> stock.issueInvitation(ticket.id().orElseThrow(), statuses.get(stock.sessionId())),
                (stock, ticket) -> stock.issueInvitations(1, statuses.get(stock.sessionId())));
    }

    /** 걸기 전 상태로 돌린다. */
    void withdraw(long eventId, List<Ticket> tickets) {
        change(eventId, tickets, (stock, ticket) -> stock.withdrawInvitation(ticket.id().orElseThrow()),
                (stock, ticket) -> stock.withdrawInvitations(1));
    }

    private void change(long eventId, List<Ticket> tickets, BiConsumer<SeatStock, Ticket> changeSeat,
            BiConsumer<QuantityZoneStock, Ticket> changeZone) {
        List<Ticket> seated = tickets.stream().filter(ticket -> ticket.seatId().isPresent()).toList();
        if (!seated.isEmpty()) {
            EventInventory inventory = inventoryRepository.findSeatsForUpdate(eventId,
                    seated.stream().map(ticket -> ticket.seatId().getAsLong()).sorted().toList());
            List<SeatStock> changed = new ArrayList<>();
            for (Ticket ticket : seated) {
                SeatStock stock = inventory.session(ticket.sessionIds().getFirst()).seat(ticket.seatId().getAsLong());
                changeSeat.accept(stock, ticket);
                changed.add(stock);
            }
            inventoryRepository.updateSeats(changed);
        }
        Map<Long, List<Ticket>> byZone = tickets.stream().filter(ticket -> ticket.seatId().isEmpty())
                .collect(Collectors.groupingBy(Ticket::zoneId));
        byZone.keySet().stream().sorted().forEach(zoneId -> {
            EventInventory inventory = inventoryRepository.findQuantityZoneForUpdate(eventId, zoneId);
            for (Ticket ticket : byZone.get(zoneId)) {
                ticket.sessionIds().forEach(sessionId -> changeZone.accept(inventory.session(sessionId).quantityZone(zoneId), ticket));
            }
            inventoryRepository.updateStaffShares(inventory.sessions().stream().map(session -> session.quantityZone(zoneId)).toList());
        });
    }
}
