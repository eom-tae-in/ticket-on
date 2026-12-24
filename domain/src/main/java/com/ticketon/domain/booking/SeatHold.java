package com.ticketon.domain.booking;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.SeatsPerSelectionLimit;
import com.ticketon.domain.pricing.EarlyBird;
import com.ticketon.domain.pricing.EarlyBirdAllocation;
import com.ticketon.domain.pricing.EarlyBirdShare;
import com.ticketon.domain.pricing.EarlyBirds;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketProduct;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;

/**
 * 선점 — 결제 전까지 좌석(또는 구역과 수량) · 조기예매 몫 · 가격을 한 묶음으로 잠근다(docs/06 "선점이 잠그는 것 셋", docs/14 "선점"). 예매 건보다 먼저
 * 있다 — 좌석(매수) 선택 화면에 들어가는 순간 생기고, 결제창을 열 때 예매 건이 만들어진다.
 * <ul>
 *   <li><b>자리</b> — 지정석이면 좌석 하나마다 티켓 한 장, 수량형이면 구역 하나와 수량, 묶음권이면 날짜마다 고른 회차들과 수량이다. 좌석과 수량형을
 *       섞지 않는다.</li>
 *   <li><b>1회 선택 매수</b> — 담긴 티켓 장수가 한도를 넘지 않는다. 묶음권은 장수로 센다(3일권 4장 = 4매).</li>
 *   <li><b>조기예매 몫</b> — 담는 순간 잡는다. 조기예매 쪽에는 <b>어떤 경우에도 돌려주지 않는다</b>(docs/05 "소진되면 영구 마감").</li>
 *   <li><b>가격</b> — 담은 순간의 기본 가격과 할인을 티켓마다 잠근다.</li>
 *   <li><b>시간</b> — {@link SeatHoldTimer}. 만료되면 자리는 풀리고 몫은 그대로다.</li>
 * </ul>
 *
 * <h2>한 선점 안에서는 잡은 몫을 다시 쓴다</h2>
 * 좌석을 눌렀다 놓고 다른 좌석을 누르면, 놓은 티켓의 몫을 새 티켓이 이어받는다({@link #spareEarlyBirds}). 조기예매에 돌려주는 것이 아니라 이 선점이
 * 계속 쥐고 있는 것이다. 그러지 않으면 한 사람이 좌석을 서른 번 눌렀다 놓기만 해도 30장이 모두 사라진다 — docs/05가 몫 고갈을 "한 번에 선점 가능한 매수
 * 상한"으로 막는다고 한 것은 한 선점이 상한보다 많은 몫을 쓰지 않는다는 뜻이다. 남은 몫은 그 조기예매가 닿는 구역 · 상품의 티켓에만 붙고, 정가로 담긴
 * 티켓이 있으면 그 티켓에 먼저 붙는다.
 *
 * <h2>정가 확인</h2>
 * 닿는 조기예매가 기간 안인데 몫이 모자라면 자리는 잡되 정가로 진행할지 묻는다({@link #confirmRegularPrice}, {@link #cancelUnconfirmed}). 답하기
 * 전에는 결제로 갈 수 없다. <b>이미 [계속]을 누른 정가와 같은 가격의 티켓은 다시 묻지 않는다</b> — 4석을 고르며 같은 물음에 네 번 답하지 않게 한다.
 *
 * 이 두 가지와 아래 "한 행사에 하나"는 docs/99 E "좌석 선점"에 정한 것이다.
 *
 * <h2>한 행사에 하나</h2>
 * 관객은 한 행사에서 선점을 하나만 갖는다 — 창을 여럿 띄워 1회 선택 매수를 우회하지 못한다(docs/06 "동시에 선점할 수 있는 좌석 수 = 1회 선택 매수").
 * 같은 회차로 다시 들어오면 그 선점을 이어 쓰고({@link #isFor}), 다른 회차를 고르면 앞의 선점을 푼다({@link #replace}).
 * <p>
 * 재고 줄(좌석 상태 · 선점 수)은 재고가 갖는다 — 유스케이스가 같은 트랜잭션에서 함께 바꾼다. 저장소에서 다시 읽을 때는 {@link #restore}를 쓴다. 현재
 * 시각은 인자로 받는다.
 */
public final class SeatHold {

    private final Long id;
    private final long eventId;
    private final long audienceAccountId;
    private final List<Long> sessionIds;
    private final Long bundleProductId;
    private final TicketReplacement replacement;
    private SeatHoldStatus status;
    private SeatHoldTimer timer;
    private List<HeldTicket> tickets;
    private List<HeldEarlyBird> spareEarlyBirds;

    private SeatHold(Long id, long eventId, long audienceAccountId, List<Long> sessionIds, Long bundleProductId, SeatHoldStatus status,
            SeatHoldTimer timer, List<HeldTicket> tickets, List<HeldEarlyBird> spareEarlyBirds, TicketReplacement replacement) {
        if (eventId < 1 || audienceAccountId < 1) {
            throw new IllegalArgumentException("행사 · 계정 id는 1 이상이어야 합니다: 행사 " + eventId + ", 계정 " + audienceAccountId);
        }
        this.id = id;
        this.eventId = eventId;
        this.audienceAccountId = audienceAccountId;
        this.sessionIds = Objects.requireNonNull(sessionIds, "sessionIds").stream().sorted().toList();
        this.bundleProductId = bundleProductId;
        this.replacement = replacement;
        this.status = Objects.requireNonNull(status, "status");
        this.timer = Objects.requireNonNull(timer, "timer");
        this.tickets = List.copyOf(tickets);
        this.spareEarlyBirds = List.copyOf(spareEarlyBirds);
        requireConsistent();
    }

    /**
     * 좌석(매수) 선택 화면에 들어왔다 — 아무것도 담지 않은 선점이 생기고 10분이 돈다. 회차를 고를 수 있는지는 예매 자격 판정이 먼저 본다
     * ({@link BookingEligibilityJudge#atSessionChoice}).
     */
    public static SeatHold start(long eventId, long audienceAccountId, BookingSelection selection, Instant now) {
        return new SeatHold(null, eventId, audienceAccountId, selection.sessionIds(), bundleProductIdOf(selection), SeatHoldStatus.ACTIVE,
                SeatHoldTimer.start(now), List.of(), List.of(), null);
    }

    /**
     * 가진 티켓을 바꾸려고 좌석(매수) 선택 화면에 들어왔다 — 바꿀 티켓의 자리는 그대로 두고 새 자리를 따로 잡는다(docs/08 "변경 중에는 기존 좌석을
     * 유지합니다"). 한 번에 담을 수 있는 매수는 바꿀 장수다.
     */
    public static SeatHold startForChange(long eventId, long audienceAccountId, BookingSelection selection, TicketReplacement replacement,
            Instant now) {
        return new SeatHold(null, eventId, audienceAccountId, selection.sessionIds(), bundleProductIdOf(selection), SeatHoldStatus.ACTIVE,
                SeatHoldTimer.start(now), List.of(), List.of(), Objects.requireNonNull(replacement, "replacement"));
    }

    /**
     * 저장소에서 읽은 값으로 선점을 되살린다.
     *
     * @param bundleProductId 묶음권이면 그 상품. 아니면 null
     * @param replacement     변경이면 바꿀 티켓. 새 예매면 null
     * @throws IllegalArgumentException 값이 서로 어긋나면(끝난 선점에 티켓이 있음, 좌석과 수량이 섞임 등)
     */
    public static SeatHold restore(long id, long eventId, long audienceAccountId, List<Long> sessionIds, Long bundleProductId,
            SeatHoldStatus status, SeatHoldTimer timer, List<HeldTicket> tickets, List<HeldEarlyBird> spareEarlyBirds,
            TicketReplacement replacement) {
        if (id < 1) {
            throw new IllegalArgumentException("선점 id는 1 이상이어야 합니다: " + id);
        }
        return new SeatHold(id, eventId, audienceAccountId, sessionIds, bundleProductId, status, timer, tickets, spareEarlyBirds, replacement);
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    public long eventId() {
        return eventId;
    }

    public long audienceAccountId() {
        return audienceAccountId;
    }

    /** 고른 회차 — id 차례. 묶음권이면 날짜마다 하나씩이다. */
    public List<Long> sessionIds() {
        return sessionIds;
    }

    /** 묶음권이면 그 상품. */
    public OptionalLong bundleProductId() {
        return bundleProductId == null ? OptionalLong.empty() : OptionalLong.of(bundleProductId);
    }

    /** 변경이면 바꿀 티켓. 새 예매면 비어 있다. */
    public Optional<TicketReplacement> replacement() {
        return Optional.ofNullable(replacement);
    }

    /** 이 선점에 담을 수 있는 장수 — 새 예매는 1회 선택 매수, 변경은 바꿀 장수다. */
    public int maxTickets(SeatsPerSelectionLimit limit) {
        return replacement == null ? limit.maxSeats() : replacement.count();
    }

    public SeatHoldStatus status() {
        return status;
    }

    public SeatHoldTimer timer() {
        return timer;
    }

    /** 담긴 티켓 — 담은 차례. 끝난 선점이면 비어 있다. */
    public List<HeldTicket> tickets() {
        return tickets;
    }

    /** 놓은 티켓이 받았던 몫 — 이 선점이 다음에 담는 티켓이 이어받는다. */
    public List<HeldEarlyBird> spareEarlyBirds() {
        return spareEarlyBirds;
    }

    /** 담긴 티켓의 가격 합계 — 쿠폰을 넣기 전. */
    public Money totalPrice() {
        return Money.sum(tickets.stream().map(HeldTicket::price).toList());
    }

    /** 정가로 진행할지 물어야 하는 티켓이 있는지. */
    public boolean awaitsRegularPriceConfirmation() {
        return tickets.stream().anyMatch(HeldTicket::awaitsRegularPriceConfirmation);
    }

    /** 좌석 선택 화면이 보일 남은 시간 — 끝난 선점이면 0이다. */
    public Duration timeLeftAt(Instant now) {
        return status == SeatHoldStatus.ACTIVE ? timer.timeLeftAt(now) : Duration.ZERO;
    }

    /** 같은 회차(와 같은 묶음권)를 같은 까닭(새 예매, 또는 같은 티켓의 변경)으로 고른 선점인지 — 새로 고침하거나 다시 들어오면 이어 쓴다. */
    public boolean isFor(BookingSelection selection, Optional<TicketReplacement> replacing) {
        return replacement().equals(replacing) && sessionIds.equals(selection.sessionIds().stream().sorted().toList())
                && Objects.equals(bundleProductId, bundleProductIdOf(selection));
    }

    /**
     * 시간이 끝나 정리할 선점인지. <b>결제창을 연 뒤의 선점은 정리하지 않는다</b> — 승인이 나고 있을 수 있어 결제 쪽이 결과를 보고 푼다(docs/06 "돈을
     * 받았으면 좌석은 반드시 준다").
     */
    public boolean isDueToExpireAt(Instant now) {
        return status == SeatHoldStatus.ACTIVE && timer.stage() == SeatHoldTimerStage.SEAT_SELECTION && timer.isExpiredAt(now);
    }

    /**
     * 살아 있어야 한다 — 요청마다 먼저 본다. 정리 작업이 아직 돌지 않았어도 시각으로 판정한다.
     *
     * @throws RuleViolationException 시간이 끝났으면({@link BookingErrorCode#SEAT_HOLD_EXPIRED})
     * @throws ConflictException      다른 화면에서 새로 골라 풀렸으면({@link BookingErrorCode#SEAT_HOLD_REPLACED})
     */
    public void requireActiveAt(Instant now) {
        switch (status) {
            case ACTIVE -> timer.requireRunningAt(now);
            case REPLACED -> throw new ConflictException(BookingErrorCode.SEAT_HOLD_REPLACED, describe());
            case EXPIRED -> throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_EXPIRED, describe());
            case COMPLETED -> throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_COMPLETED, describe());
        }
    }

    /**
     * 좌석 하나를 담는다. 이미 담은 좌석이면 그대로 둔다.
     *
     * @param basePrice  그 좌석의 지금 회차 가격
     * @param earlyBirds 그 행사의 조기예매 — 줄을 잠그고 읽은 것. 잡은 만큼 사용 수가 는다
     * @param limit      그 행사의 1회 선택 매수
     * @return 조기예매에서 새로 잡은 몫 — 유스케이스가 사용 수를 이만큼 늘려 저장한다. 없으면 비어 있다
     * @throws RuleViolationException 1회 선택 매수를 넘으면({@link BookingErrorCode#SEATS_PER_SELECTION_EXCEEDED}), 수량형 매수를 담고 있으면
     *                                ({@link BookingErrorCode#SEATS_AND_QUANTITY_NOT_MIXED}), 결제창을 열었거나 시간이 끝났으면
     */
    public List<EarlyBirdShare> addSeat(long seatId, long zoneId, Money basePrice, EarlyBirds earlyBirds, SeatsPerSelectionLimit limit,
            Instant now) {
        requireChangeableAt(now);
        if (bundleProductId != null) {
            throw new IllegalArgumentException("묶음권은 좌석을 고르지 않습니다: " + describe());
        }
        if (tickets.stream().anyMatch(ticket -> ticket.isSeat(seatId))) {
            return List.of();
        }
        if (holdsQuantity()) {
            throw new RuleViolationException(BookingErrorCode.SEATS_AND_QUANTITY_NOT_MIXED, describe());
        }
        requireTicketCountWithin(limit, tickets.size() + 1);
        return add(1, zoneId, OptionalLong.of(seatId), basePrice, earlyBirds, now);
    }

    /**
     * 좌석 하나를 놓는다. 놓은 티켓의 몫은 이 선점에 남고, 정가로 담긴 다른 티켓이 있으면 그 티켓이 받는다.
     *
     * @param earlyBirds 그 행사의 조기예매 — 남은 몫이 어느 티켓에 닿는지 본다. 사용 수는 바뀌지 않는다
     * @return 놓았는지 — 담지 않은 좌석이면 false
     */
    public boolean removeSeat(long seatId, EarlyBirds earlyBirds, Instant now) {
        requireChangeableAt(now);
        Optional<HeldTicket> removed = tickets.stream().filter(ticket -> ticket.isSeat(seatId)).findFirst();
        if (removed.isEmpty()) {
            return false;
        }
        remove(List.of(removed.get()));
        useSpareEarlyBirds(earlyBirds);
        return true;
    }

    /**
     * 수량형 구역의 매수를 정한다 — 묶음권이면 장수다. 다른 구역을 담고 있었으면 놓고 새 구역으로 담는다. 0이면 모두 놓는다. 줄이면 정가 티켓부터 놓는다.
     *
     * @param count      이번에 담을 매수, 0 이상
     * @param basePrice  한 장의 지금 가격(회차 가격 또는 묶음권 가격). 이미 담은 티켓은 담은 때의 가격 그대로다
     * @param earlyBirds {@link #addSeat}와 같다
     * @param limit      그 행사의 1회 선택 매수
     * @return 조기예매에서 새로 잡은 몫
     * @throws RuleViolationException {@link #addSeat}와 같다. 좌석을 담고 있으면 {@link BookingErrorCode#SEATS_AND_QUANTITY_NOT_MIXED}
     */
    public List<EarlyBirdShare> chooseQuantity(long zoneId, int count, Money basePrice, EarlyBirds earlyBirds, SeatsPerSelectionLimit limit,
            Instant now) {
        requireChangeableAt(now);
        if (count < 0) {
            throw new IllegalArgumentException("매수는 0 이상이어야 합니다: " + count);
        }
        requireNoSeats();
        requireTicketCountWithin(limit, count);
        remove(tickets.stream().filter(ticket -> ticket.zoneId() != zoneId).toList());
        if (count < tickets.size()) {
            List<HeldTicket> regularLast = tickets.stream()
                    .sorted(Comparator.comparing((HeldTicket ticket) -> ticket.earlyBird().isEmpty()))
                    .toList();
            remove(regularLast.subList(count, regularLast.size()));
        }
        int added = count - tickets.size();
        return added == 0 ? List.of() : add(added, zoneId, OptionalLong.empty(), basePrice, earlyBirds, now);
    }

    /**
     * 정가로 진행한다 — [계속]. 답을 기다리던 티켓이 모두 정가로 확정된다.
     *
     * @return 답을 기다리던 티켓이 있었는지
     */
    public boolean confirmRegularPrice(Instant now) {
        requireChangeableAt(now);
        boolean awaiting = awaitsRegularPriceConfirmation();
        tickets = tickets.stream()
                .map(ticket -> ticket.awaitsRegularPriceConfirmation() ? ticket.atRegularPrice(RegularPriceConfirmation.CONFIRMED) : ticket)
                .toList();
        return awaiting;
    }

    /**
     * 정가로 진행하지 않는다 — [좌석 취소]. 답을 기다리던 티켓을 놓는다. 몫을 받은 티켓은 그대로 남는다.
     *
     * @return 놓은 티켓 — 유스케이스가 그 자리를 푼다
     */
    public List<HeldTicket> cancelUnconfirmed(Instant now) {
        requireChangeableAt(now);
        List<HeldTicket> unconfirmed = tickets.stream().filter(HeldTicket::awaitsRegularPriceConfirmation).toList();
        remove(unconfirmed);
        return unconfirmed;
    }

    /**
     * 결제창을 연다 — 7분이 새로 돈다({@link SeatHoldTimer#openPayment}).
     *
     * @throws RuleViolationException 담은 것이 없거나({@link BookingErrorCode#SEAT_HOLD_EMPTY}), 정가 확인을 기다리거나
     *                                ({@link BookingErrorCode#REGULAR_PRICE_NOT_CONFIRMED}), 시간이 끝났으면
     */
    public void openPayment(Instant now) {
        requireReadyToPayAt(now);
        timer = timer.openPayment(now);
    }

    /**
     * 결제로 갈 수 있는 상태인지 — 결제 화면에 들어올 때와 결제창을 열 때 본다.
     *
     * @throws RuleViolationException {@link #openPayment}와 같다
     */
    public void requireReadyToPayAt(Instant now) {
        requireActiveAt(now);
        if (tickets.isEmpty()) {
            throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_EMPTY, describe());
        }
        if (awaitsRegularPriceConfirmation()) {
            throw new RuleViolationException(BookingErrorCode.REGULAR_PRICE_NOT_CONFIRMED, describe());
        }
        if (replacement != null && tickets.size() != replacement.count()) {
            throw new RuleViolationException(BookingErrorCode.CHANGE_TICKET_COUNT_DIFFERS, describe() + ", 바꿀 티켓 " + replacement.count() + "장");
        }
    }

    /** 결제에 실패했다 — 자리를 지키고 결제창을 열기 직전 남은 시간을 되살린다({@link SeatHoldTimer#failPayment}). */
    public void failPayment(Instant now) {
        requireActiveAt(now);
        timer = timer.failPayment(now);
    }

    /**
     * 관객이 다른 회차를 새로 골랐다 — 이 선점을 끝낸다. 담긴 자리는 풀리고 잡은 몫은 사라진다.
     *
     * @return 담겨 있던 티켓 — 유스케이스가 그 자리를 푼다
     * @throws RuleViolationException 결제창을 열어 둔 선점이면({@link BookingErrorCode#SEAT_HOLD_IN_PAYMENT})
     */
    public List<HeldTicket> replace() {
        requireActive();
        if (timer.stage() == SeatHoldTimerStage.PAYMENT) {
            throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_IN_PAYMENT, describe());
        }
        return end(SeatHoldStatus.REPLACED);
    }

    /**
     * 시간이 끝나 정리한다 — 담긴 자리는 풀리고 잡은 몫은 돌아가지 않는다.
     *
     * @return 담겨 있던 티켓 — 유스케이스가 그 자리를 푼다
     * @throws IllegalStateException 정리할 선점이 아니면({@link #isDueToExpireAt})
     */
    public List<HeldTicket> expire(Instant now) {
        if (!isDueToExpireAt(now)) {
            throw new IllegalStateException("정리할 선점이 아닙니다: " + describe());
        }
        return end(SeatHoldStatus.EXPIRED);
    }

    /** 결제창을 연 채 시간이 끝났는지 — 정리하기 전에 결제가 승인되고 있지 않은지 예매 건을 먼저 본다({@link #isDueToExpireAt}). */
    public boolean isPaymentOverdueAt(Instant now) {
        return status == SeatHoldStatus.ACTIVE && timer.stage() == SeatHoldTimerStage.PAYMENT && timer.isExpiredAt(now);
    }

    /**
     * 관객이 결제창을 열고 돌아오지 않았다 — 담긴 자리는 풀리고 잡은 몫은 돌아가지 않는다(docs/06 "브라우저를 닫고 사라짐"). 승인을 요청한 예매 건이
     * 있으면 부르지 않는다.
     *
     * @return 담겨 있던 티켓 — 유스케이스가 그 자리를 푼다
     * @throws IllegalStateException 결제 시간이 남았거나 결제 단계가 아니면({@link #isPaymentOverdueAt})
     */
    public List<HeldTicket> expireUnpaid(Instant now) {
        if (!isPaymentOverdueAt(now)) {
            throw new IllegalStateException("결제 시간이 끝난 선점이 아닙니다: " + describe());
        }
        return end(SeatHoldStatus.EXPIRED);
    }

    /**
     * 결제가 승인됐다 — 잡은 자리를 판다. 결제 시간이 그 사이 끝났어도 끝낸다: 돈을 받았으면 좌석은 반드시 준다(docs/06 "타이머는 결제창을 열면 재설정").
     *
     * @throws IllegalStateException 끝난 선점이거나 결제창을 열지 않았으면
     */
    public void complete() {
        requireActive();
        if (timer.stage() != SeatHoldTimerStage.PAYMENT) {
            throw new IllegalStateException("결제창을 열지 않은 선점입니다: " + describe());
        }
        end(SeatHoldStatus.COMPLETED);
    }

    /**
     * 승인은 났는데 자리를 확정하지 못해 전액 환불한다 — 남은 자리를 풀고 끝낸다. 이미 끝난 선점이면 풀 것이 없다.
     *
     * @return 담겨 있던 티켓
     */
    public List<HeldTicket> endForPaymentError() {
        return status == SeatHoldStatus.ACTIVE ? end(SeatHoldStatus.EXPIRED) : List.of();
    }

    private List<HeldTicket> end(SeatHoldStatus ended) {
        List<HeldTicket> released = tickets;
        tickets = List.of();
        spareEarlyBirds = List.of();
        status = ended;
        return released;
    }

    private List<EarlyBirdShare> add(int count, long zoneId, OptionalLong seatId, Money basePrice, EarlyBirds earlyBirds, Instant now) {
        boolean alreadyConfirmed = tickets.stream().anyMatch(ticket -> ticket.basePrice().equals(basePrice)
                && ticket.regularPriceConfirmation() == RegularPriceConfirmation.CONFIRMED);
        HeldTicket regular = new HeldTicket(zoneId, seatId, basePrice, Optional.empty(), RegularPriceConfirmation.NOT_NEEDED);
        List<HeldTicket> grown = new ArrayList<>(tickets);
        for (int index = 0; index < count; index++) {
            grown.add(regular);
        }
        int firstAdded = tickets.size();
        tickets = List.copyOf(grown);
        useSpareEarlyBirds(earlyBirds);

        List<Integer> withoutEarlyBird = new ArrayList<>();
        for (int index = firstAdded; index < tickets.size(); index++) {
            if (tickets.get(index).earlyBird().isEmpty()) {
                withoutEarlyBird.add(index);
            }
        }
        if (withoutEarlyBird.isEmpty()) {
            return List.of();
        }
        EarlyBirdAllocation allocation = earlyBirds.claim(zoneId, product(), basePrice, withoutEarlyBird.size(), now);
        List<HeldEarlyBird> claimed = allocation.shares().stream()
                .flatMap(share -> Stream.generate(() -> new HeldEarlyBird(share.earlyBirdId(), share.discount()))
                        .limit(share.count()))
                .toList();
        RegularPriceConfirmation confirmation = !allocation.needsRegularPriceConfirmation() ? RegularPriceConfirmation.NOT_NEEDED
                : alreadyConfirmed ? RegularPriceConfirmation.CONFIRMED : RegularPriceConfirmation.AWAITING;
        List<HeldTicket> priced = new ArrayList<>(tickets);
        for (int order = 0; order < withoutEarlyBird.size(); order++) {
            priced.set(withoutEarlyBird.get(order), order < claimed.size() ? regular.withEarlyBird(claimed.get(order))
                    : regular.atRegularPrice(confirmation));
        }
        tickets = List.copyOf(priced);
        return allocation.shares();
    }

    private void remove(List<HeldTicket> removed) {
        List<HeldTicket> remaining = new ArrayList<>(tickets);
        List<HeldEarlyBird> spares = new ArrayList<>(spareEarlyBirds);
        for (HeldTicket ticket : removed) {
            remaining.remove(ticket);
            ticket.earlyBird().ifPresent(spares::add);
        }
        tickets = List.copyOf(remaining);
        spareEarlyBirds = List.copyOf(spares);
    }

    /** 남은 몫을 정가 티켓에 붙인다 — 그 조기예매가 닿는 티켓에만, 여럿이면 가장 싸지는 것부터. */
    private void useSpareEarlyBirds(EarlyBirds earlyBirds) {
        List<HeldEarlyBird> spares = new ArrayList<>(spareEarlyBirds);
        List<HeldTicket> priced = new ArrayList<>(tickets);
        for (int index = 0; index < priced.size(); index++) {
            HeldTicket ticket = priced.get(index);
            if (ticket.earlyBird().isPresent()) {
                continue;
            }
            Optional<HeldEarlyBird> best = spares.stream()
                    .filter(spare -> covers(earlyBirds, spare, ticket.zoneId()))
                    .min(Comparator.comparing(spare -> spare.discount().applyTo(ticket.basePrice())));
            if (best.isPresent()) {
                spares.remove(best.get());
                priced.set(index, ticket.withEarlyBird(best.get()));
            }
        }
        tickets = List.copyOf(priced);
        spareEarlyBirds = List.copyOf(spares);
    }

    private boolean covers(EarlyBirds earlyBirds, HeldEarlyBird spare, long zoneId) {
        for (EarlyBird earlyBird : earlyBirds.all()) {
            if (earlyBird.id().isPresent() && earlyBird.id().getAsLong() == spare.earlyBirdId()) {
                return earlyBird.covers(zoneId, product());
            }
        }
        return false;
    }

    private TicketProduct product() {
        return bundleProductId == null ? TicketProduct.singleSession() : TicketProduct.bundle(bundleProductId);
    }

    /** 수량형(묶음권 포함) 매수를 담고 있는지. */
    private boolean holdsQuantity() {
        return tickets.stream().anyMatch(ticket -> ticket.seatId().isEmpty());
    }

    /**
     * 좌석 · 매수를 바꿀 수 있어야 한다 — 자리를 잡기 전에 먼저 본다.
     *
     * @throws RuleViolationException {@link #requireActiveAt}와 같고, 결제창을 열었으면({@link BookingErrorCode#SEAT_HOLD_IN_PAYMENT})
     */
    public void requireChangeableAt(Instant now) {
        requireActiveAt(now);
        if (timer.stage() == SeatHoldTimerStage.PAYMENT) {
            throw new RuleViolationException(BookingErrorCode.SEAT_HOLD_IN_PAYMENT, describe());
        }
    }

    private void requireActive() {
        if (status != SeatHoldStatus.ACTIVE) {
            throw new IllegalStateException("이미 끝난 선점입니다: " + describe());
        }
    }

    /**
     * 담을 장수가 1회 선택 매수 안이어야 한다 — 자리를 잡기 전에 먼저 본다. 묶음권은 장수로 센다.
     *
     * @throws RuleViolationException 넘으면({@link BookingErrorCode#SEATS_PER_SELECTION_EXCEEDED})
     */
    public void requireTicketCountWithin(SeatsPerSelectionLimit limit, int ticketCount) {
        if (ticketCount > maxTickets(limit)) {
            throw new RuleViolationException(BookingErrorCode.SEATS_PER_SELECTION_EXCEEDED,
                    describe() + ", " + ticketCount + "매 > " + maxTickets(limit) + "매");
        }
    }

    /**
     * 지정석을 담고 있지 않아야 한다 — 수량형 자리를 잡기 전에 먼저 본다.
     *
     * @throws RuleViolationException 담고 있으면({@link BookingErrorCode#SEATS_AND_QUANTITY_NOT_MIXED})
     */
    public void requireNoSeats() {
        if (tickets.stream().anyMatch(ticket -> ticket.seatId().isPresent())) {
            throw new RuleViolationException(BookingErrorCode.SEATS_AND_QUANTITY_NOT_MIXED, describe());
        }
    }

    private void requireConsistent() {
        if (sessionIds.isEmpty() || new HashSet<>(sessionIds).size() != sessionIds.size()) {
            throw new IllegalArgumentException("선점의 회차는 겹치지 않게 하나 이상이어야 합니다: " + sessionIds);
        }
        if (bundleProductId == null && sessionIds.size() > 1) {
            throw new IllegalArgumentException("묶음권이 아니면 회차는 하나입니다: " + sessionIds);
        }
        if (bundleProductId != null && replacement != null) {
            throw new IllegalArgumentException("묶음권으로는 변경할 수 없습니다: " + describe());
        }
        long seats = tickets.stream().filter(ticket -> ticket.seatId().isPresent()).count();
        if (seats != 0 && (seats != tickets.size() || bundleProductId != null)) {
            throw new IllegalArgumentException("좌석과 수량이 한 선점에 섞였습니다: " + describe());
        }
        if (tickets.stream().filter(ticket -> ticket.seatId().isPresent()).map(HeldTicket::seatId).distinct().count() != seats) {
            throw new IllegalArgumentException("같은 좌석이 두 번 담겼습니다: " + describe());
        }
        if (status != SeatHoldStatus.ACTIVE && !(tickets.isEmpty() && spareEarlyBirds.isEmpty())) {
            throw new IllegalArgumentException("끝난 선점은 담긴 것이 없습니다: " + describe());
        }
    }

    private static Long bundleProductIdOf(BookingSelection selection) {
        return switch (selection) {
            case BookingSelection.SingleSession _ -> null;
            case BookingSelection.Bundle bundle -> bundle.product().id().orElseThrow();
        };
    }

    private String describe() {
        return "선점 " + id + ", 행사 " + eventId + ", 회차 " + sessionIds + ", " + status + ", " + tickets.size() + "매";
    }
}
