package com.ticketon.application.booking.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.booking.port.out.SeatHoldRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.pricing.port.out.EarlyBirdRepository;
import com.ticketon.domain.account.AudienceAccount;
import com.ticketon.domain.booking.BookingChangeCalculator;
import com.ticketon.domain.booking.BookingErrorCode;
import com.ticketon.domain.booking.BookingSelection;
import com.ticketon.domain.booking.HeldTicket;
import com.ticketon.domain.booking.SeatHold;
import com.ticketon.domain.booking.TicketReplacement;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.Seat;
import com.ticketon.domain.event.SeatsPerSelectionLimit;
import com.ticketon.domain.event.ZoneKind;
import com.ticketon.domain.inventory.InventoryErrorCode;
import com.ticketon.domain.pricing.EarlyBird;
import com.ticketon.domain.pricing.EarlyBirdShare;
import com.ticketon.domain.pricing.EarlyBirds;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.ticket.Ticket;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 선점을 만들고 고치는 트랜잭션들. 행사는 부르는 쪽이 먼저 따로 읽어 넘긴다({@link EventForSaleReader}).
 * <p>
 * <b>잠금 순서</b> — 새로 시작할 때 관객 계정 줄 · 행사 줄(외래 키 확인 잠금) → 선점 줄 → 재고 줄 → 조기예매 줄. 조기예매 줄은 그 행사의 모든 관객이 함께 쓰므로 맨 뒤에 잡아 짧게
 * 쥔다. 자리를 못 잡으면 던져 트랜잭션을 되돌리므로 몫도 잡히지 않는다.
 */
@Component
class SeatHoldWriter {

    private final EventRepository eventRepository;
    private final SeatHoldRepository seatHoldRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final EarlyBirdRepository earlyBirdRepository;
    private final HeldStock heldStock;
    private final OwnTicketReader ownTicketReader;
    private final EnteredTickets enteredTickets;
    private final UnsettledBookings unsettledBookings;
    private final Clock clock;

    SeatHoldWriter(EventRepository eventRepository, SeatHoldRepository seatHoldRepository, AudienceAccountRepository audienceAccountRepository,
            EarlyBirdRepository earlyBirdRepository, HeldStock heldStock, OwnTicketReader ownTicketReader,
            EnteredTickets enteredTickets, UnsettledBookings unsettledBookings, Clock clock) {
        this.eventRepository = eventRepository;
        this.seatHoldRepository = seatHoldRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.earlyBirdRepository = earlyBirdRepository;
        this.heldStock = heldStock;
        this.ownTicketReader = ownTicketReader;
        this.enteredTickets = enteredTickets;
        this.unsettledBookings = unsettledBookings;
        this.clock = clock;
    }

    /**
     * 좌석(매수) 선택 화면에 들어왔다. 같은 회차의 선점이 살아 있으면 이어 쓰고, 다른 회차의 선점은 푼다. 계정 줄을 잠가 두 화면이 동시에 들어와도 선점이
     * 하나만 생긴다. 행사 줄의 외래 키 확인 잠금은 재고를 풀기 전에 미리 잡는다 — 행사를 잠근 채 재고를 고치는 주최자의 편집과 서로 기다리지 않게.
     */
    @Transactional
    public SeatHold start(EventForSale sale, long audienceAccountId, BookingSelection selection) {
        return open(sale, audienceAccountId, selection, Optional.empty());
    }

    /**
     * 가진 티켓을 바꾸려고 좌석(매수) 선택 화면에 들어왔다. 바꿀 티켓의 자리는 그대로 두고 새 자리를 잡을 선점을 연다({@link SeatHold#startForChange}).
     *
     * @throws RuleViolationException 변경할 수 없는 티켓이면 — 까닭은 {@link BookingChangeCalculator#refusalOf}
     * @throws ConflictException      그 예매 건의 유효한 티켓이 아니면({@link BookingErrorCode#CHANGE_CHOICE_OUTDATED})
     */
    @Transactional
    public SeatHold startForChange(EventForSale sale, long audienceAccountId, BookingSelection selection, TicketReplacement replacement) {
        return open(sale, audienceAccountId, selection, Optional.of(replacement));
    }

    private SeatHold open(EventForSale sale, long audienceAccountId, BookingSelection selection, Optional<TicketReplacement> replacement) {
        AudienceAccount audience = audienceAccountRepository.findByIdForUpdate(audienceAccountId)
                .orElseThrow(() -> new IllegalStateException("로그인한 주체의 관객 계정이 없습니다: " + audienceAccountId));
        eventRepository.findByIdForKeyShare(sale.eventId())
                .orElseThrow(() -> new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + sale.eventId()));
        Instant now = clock.instant();
        List<Ticket> ownTickets = ownTicketReader.ticketsIn(sale.eventId(), audienceAccountId);
        replacement.ifPresent(replacing -> requireChangeable(sale, ownTickets, replacing, now));
        ChangingTickets.judge(sale, audience, ownTickets, replacement).atSessionChoice(selection, now).requireEligible();

        Optional<SeatHold> active = seatHoldRepository.findActiveForUpdate(sale.eventId(), audienceAccountId);
        if (active.isPresent()) {
            SeatHold existing = active.get();
            if (existing.isFor(selection, replacement) && !existing.timer().isExpiredAt(now)) {
                return existing;
            }
            heldStock.release(existing, endForNewChoice(existing, now));
            seatHoldRepository.update(existing);
        }
        return seatHoldRepository.add(replacement
                .map(replacing -> SeatHold.startForChange(sale.eventId(), audienceAccountId, selection, replacing, now))
                .orElseGet(() -> SeatHold.start(sale.eventId(), audienceAccountId, selection, now)));
    }

    private void requireChangeable(EventForSale sale, List<Ticket> ownTickets, TicketReplacement replacement, Instant now) {
        BookingChangeCalculator calculator = ChangingTickets.calculatorOf(sale);
        List<Ticket> ofBooking = ownTickets.stream().filter(ticket -> ticket.parent().id() == replacement.bookingId()).toList();
        List<Ticket> replaced = ChangingTickets.chosen(ofBooking, replacement);
        Set<Long> entered = enteredTickets.idsAmong(replaced);
        for (Ticket ticket : replaced) {
            calculator.refusalOf(ticket, entered.contains(ticket.id().orElseThrow()), now).ifPresent(reason -> {
                throw new RuleViolationException(reason, "티켓 " + ticket.number());
            });
        }
    }

    /** 앞의 선점을 끝낸다 — 결제창을 열어 둔 채 시간이 끝난 것도 정리 작업을 기다리지 않는다. 결제가 진행 중이면 던진다. */
    private List<HeldTicket> endForNewChoice(SeatHold existing, Instant now) {
        if (existing.isDueToExpireAt(now)) {
            return existing.expire(now);
        }
        if (existing.isPaymentOverdueAt(now) && unsettledBookings.abandon(existing, now)) {
            return existing.expireUnpaid(now);
        }
        return existing.replace();
    }

    /** 좌석 하나를 잡는다. 이미 이 선점이 잡은 좌석이면 그대로 둔다. */
    @Transactional
    public SeatHold holdSeat(EventForSale sale, long audienceAccountId, long holdId, long seatId) {
        SeatHold hold = lock(holdId, audienceAccountId);
        Instant now = clock.instant();
        hold.requireChangeableAt(now);
        if (hold.tickets().stream().anyMatch(ticket -> ticket.seatId().isPresent() && ticket.seatId().getAsLong() == seatId)) {
            return hold;
        }
        BookingSelection selection = sale.selectionOf(hold);
        long zoneId = zoneOfSeatForSale(sale, seatId);
        Money price = sale.priceIn(zoneId, selection);
        hold.requireTicketCountWithin(limitOf(sale), hold.tickets().size() + 1);
        requireEligible(sale, hold, selection, hold.tickets().size() + 1, now);

        heldStock.holdSeat(hold, seatId);
        EarlyBirds earlyBirds = earlyBirdRepository.findByEventIdForUpdate(sale.eventId());
        claim(earlyBirds, hold.addSeat(seatId, zoneId, price, earlyBirds, limitOf(sale), now));
        seatHoldRepository.update(hold);
        return hold;
    }

    /** 좌석 하나를 놓는다. 잡지 않은 좌석이면 그대로 둔다. */
    @Transactional
    public SeatHold releaseSeat(long audienceAccountId, long holdId, long seatId) {
        SeatHold hold = lock(holdId, audienceAccountId);
        List<HeldTicket> before = hold.tickets();
        if (hold.removeSeat(seatId, earlyBirdRepository.findByEventId(hold.eventId()), clock.instant())) {
            heldStock.release(hold, before.stream().filter(ticket -> ticket.seatId().getAsLong() == seatId).toList());
            seatHoldRepository.update(hold);
        }
        return hold;
    }

    /** 수량형 구역(묶음권 포함)의 매수를 정한다. 다른 구역을 담고 있었으면 놓는다. 0이면 모두 놓는다. */
    @Transactional
    public SeatHold chooseQuantity(EventForSale sale, long audienceAccountId, long holdId, long zoneId, int count) {
        SeatHold hold = lock(holdId, audienceAccountId);
        Instant now = clock.instant();
        hold.requireChangeableAt(now);
        BookingSelection selection = sale.selectionOf(hold);
        if (sale.floorPlan().zone(zoneId).kind() != ZoneKind.QUANTITY) {
            throw new NotFoundException(InventoryErrorCode.INVENTORY_ZONE_NOT_FOUND, "수량형 구역이 아님: 구역 " + zoneId);
        }
        Money price = sale.priceIn(zoneId, selection);
        hold.requireNoSeats();
        hold.requireTicketCountWithin(limitOf(sale), count);
        if (count > 0) {
            requireEligible(sale, hold, selection, count, now);
        }

        List<HeldTicket> otherZones = hold.tickets().stream().filter(ticket -> ticket.zoneId() != zoneId).toList();
        List<HeldTicket> sameZone = hold.tickets().stream().filter(ticket -> ticket.zoneId() == zoneId).toList();
        int added = count - sameZone.size();
        List<HeldTicket> released = added >= 0 ? otherZones
                : Stream.concat(otherZones.stream(), sameZone.subList(0, -added).stream()).toList();
        heldStock.changeQuantity(hold, released, zoneId, Math.max(0, added));
        EarlyBirds earlyBirds = added > 0 ? earlyBirdRepository.findByEventIdForUpdate(sale.eventId()) : EarlyBirds.of(List.of());
        claim(earlyBirds, hold.chooseQuantity(zoneId, count, price, earlyBirds, limitOf(sale), now));
        seatHoldRepository.update(hold);
        return hold;
    }

    /** 조기예매가 마감된 티켓을 정가로 산다고 답했다. */
    @Transactional
    public SeatHold confirmRegularPrice(long audienceAccountId, long holdId) {
        SeatHold hold = lock(holdId, audienceAccountId);
        if (hold.confirmRegularPrice(clock.instant())) {
            seatHoldRepository.update(hold);
        }
        return hold;
    }

    /** 조기예매가 마감된 티켓을 사지 않겠다고 답했다 — 묻던 티켓의 자리만 푼다. */
    @Transactional
    public SeatHold cancelUnconfirmed(long audienceAccountId, long holdId) {
        SeatHold hold = lock(holdId, audienceAccountId);
        List<HeldTicket> released = hold.cancelUnconfirmed(clock.instant());
        if (!released.isEmpty()) {
            heldStock.release(hold, released);
            seatHoldRepository.update(hold);
        }
        return hold;
    }

    private SeatHold lock(long holdId, long audienceAccountId) {
        return seatHoldRepository.findByIdForUpdate(holdId)
                .filter(hold -> hold.audienceAccountId() == audienceAccountId)
                .orElseThrow(() -> new NotFoundException(BookingErrorCode.SEAT_HOLD_NOT_FOUND, "선점 " + holdId + ", 계정 " + audienceAccountId));
    }

    /** 고르는 사이 판매가 멈췄거나 예매가 마감됐거나 이용 정지됐을 수 있어 담을 때마다 다시 본다. */
    private void requireEligible(EventForSale sale, SeatHold hold, BookingSelection selection, int ticketCount, Instant now) {
        AudienceAccount audience = audienceAccountRepository.findById(hold.audienceAccountId()).orElseThrow();
        ChangingTickets.judge(sale, audience, ownTicketReader.ticketsIn(sale.eventId(), hold.audienceAccountId()), hold.replacement())
                .atTicketChoice(selection, ticketCount, now).requireEligible();
    }

    /** 관객이 고를 수 있는 좌석의 구역 — 꺼진 좌석과 구역에 배정하지 않은 좌석은 팔지 않는다. */
    private static long zoneOfSeatForSale(EventForSale sale, long seatId) {
        Seat seat = sale.floorPlan().seat(seatId);
        if (!seat.isActive() || seat.zoneId().isEmpty()) {
            throw new RuleViolationException(InventoryErrorCode.SEAT_NOT_FOR_SALE, "좌석 " + seatId + " — 꺼졌거나 구역 없음");
        }
        return seat.zoneId().getAsLong();
    }

    private static SeatsPerSelectionLimit limitOf(EventForSale sale) {
        return sale.event().bookingSettings().seatsPerSelection();
    }

    /** 새로 잡은 몫만큼 사용 수를 늘린다. 줄을 잠그고 읽어 나눴으므로 모자랄 수 없다. */
    private void claim(EarlyBirds earlyBirds, List<EarlyBirdShare> shares) {
        for (EarlyBirdShare share : shares) {
            EarlyBird earlyBird = earlyBirds.all().stream()
                    .filter(candidate -> candidate.id().getAsLong() == share.earlyBirdId())
                    .findFirst()
                    .orElseThrow();
            if (!earlyBirdRepository.claim(share.earlyBirdId(), share.count(), earlyBird.highestUrgencyReached())) {
                throw new IllegalStateException("잠근 조기예매에서 몫을 잡지 못했습니다: 조기예매 " + share.earlyBirdId());
            }
        }
    }
}
