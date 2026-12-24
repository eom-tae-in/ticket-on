package com.ticketon.domain.event;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 회차 — 날짜 아래에서 재고가 붙는 유일한 곳(docs/02 "날짜와 회차", docs/14 "2층 — 재고"). 좌석별 판매 상태 · 정원 · 판매 제외는 재고가 회차를
 * 가리켜 갖고, 티켓도 회차를 가리킨다.
 * <ul>
 *   <li><b>시간</b> — 회차형만 회차가 시간을 갖는다({@link TimedSessionTime} — 시작 필수, 종료 선택). 종일형 회차는 시간을 갖지 않고 그
 *       날짜의 운영 시간을 쓴다({@link EventSchedule#operatingHoursOn}).</li>
 *   <li><b>출연</b>(선택, {@link SessionPerformers}) — 회차마다 누가 나오는지.</li>
 *   <li><b>가격 조정</b>({@link SessionPriceAdjustment}) — 회차당 하나, 모든 구역에 같이 적용. 처음에는 조정 없음.</li>
 *   <li><b>취소 시각</b> — 비어 있으면 취소되지 않은 회차다. 취소된 회차는 '마지막 회차'에서 빠진다({@link EventSchedule#lastSession}).
 *       환불 · 배상 · 알림은 회차 취소가 한다({@code domain.eventchange}).</li>
 *   <li><b>실제 시작 · 멈춘 시각</b> — 공연 지연과 공연 중단을 처리하며 적는다. 비어 있으면 처리하지 않았다. 멈춘 회차는 더 팔지 않는다.</li>
 * </ul>
 * 회차의 시각(예매 종료 · 검표 시작 · 회차 상태)은 날짜와 운영 시간을 알아야 계산되므로 일정이 읽어 준다({@link EventSchedule#timesOf}).
 * 시간 · 출연 · 가격 조정을 바꾸는 일도 같은 날짜의 다른 회차와 맞춰 봐야 해서 일정을 거친다.
 * <p>
 * 저장소에서 다시 읽을 때는 {@link #restore}를 쓴다. 저장 전 회차는 id가 없다.
 */
public final class EventSession {

    private final Long id;
    private TimedSessionTime time;
    private SessionPerformers performers;
    private SessionPriceAdjustment priceAdjustment;
    private Instant cancelledAt;
    private Instant actualStartedAt;
    private Instant stoppedAt;

    private EventSession(Long id, TimedSessionTime time, SessionPerformers performers, SessionPriceAdjustment priceAdjustment,
            Instant cancelledAt, Instant actualStartedAt, Instant stoppedAt) {
        this.id = id;
        this.time = time;
        this.performers = performers;
        this.priceAdjustment = Objects.requireNonNull(priceAdjustment, "priceAdjustment");
        this.cancelledAt = cancelledAt;
        this.actualStartedAt = actualStartedAt;
        this.stoppedAt = stoppedAt;
    }

    /** 회차형의 새 회차 — 출연 없음, 가격 조정 없음. */
    static EventSession newTimed(TimedSessionTime time) {
        return new EventSession(null, Objects.requireNonNull(time, "time"), null, SessionPriceAdjustment.none(), null, null, null);
    }

    /** 종일형의 새 회차 — 시간은 그 날짜의 운영 시간을 쓴다. 출연 없음, 가격 조정 없음. */
    static EventSession newAllDay() {
        return new EventSession(null, null, null, SessionPriceAdjustment.none(), null, null, null);
    }

    /**
     * 저장소에서 읽은 값으로 회차를 되살린다. 회차 방식과 맞는지(회차형만 시간이 있다)는 일정이 되살릴 때 맞춰 본다({@link EventSchedule#restore}).
     *
     * @param time        회차형 회차의 시간. 종일형이면 null
     * @param performers  출연. 없으면 null
     * @param cancelledAt 취소 시각. 취소되지 않았으면 null
     */
    public static EventSession restore(long id, TimedSessionTime time, SessionPerformers performers,
            SessionPriceAdjustment priceAdjustment, Instant cancelledAt) {
        return restore(id, time, performers, priceAdjustment, cancelledAt, null, null);
    }

    /**
     * 공연 당일에 처리한 것까지 되살린다.
     *
     * @param actualStartedAt 공연 지연으로 처리하며 적은 실제 시작 시각. 처리하지 않았으면 null
     * @param stoppedAt       공연 중단으로 처리하며 적은 멈춘 시각. 처리하지 않았으면 null
     */
    public static EventSession restore(long id, TimedSessionTime time, SessionPerformers performers,
            SessionPriceAdjustment priceAdjustment, Instant cancelledAt, Instant actualStartedAt, Instant stoppedAt) {
        if (id < 1) {
            throw new IllegalArgumentException("회차 id는 1 이상이어야 합니다: " + id);
        }
        return new EventSession(id, time, performers, priceAdjustment, cancelledAt, actualStartedAt, stoppedAt);
    }

    /** 저장 전이면 비어 있다. */
    public OptionalLong id() {
        return id == null ? OptionalLong.empty() : OptionalLong.of(id);
    }

    /** 회차형 회차의 시간. 종일형 회차는 비어 있다 — 그 날짜의 운영 시간을 쓴다. */
    public Optional<TimedSessionTime> time() {
        return Optional.ofNullable(time);
    }

    /** 출연. 적지 않았으면 비어 있다. */
    public Optional<SessionPerformers> performers() {
        return Optional.ofNullable(performers);
    }

    public SessionPriceAdjustment priceAdjustment() {
        return priceAdjustment;
    }

    /** 취소된 회차인지. */
    public boolean isCancelled() {
        return cancelledAt != null;
    }

    /** 회차를 취소한다. 취소는 되돌리지 않는다. */
    void cancel(Instant now) {
        if (cancelledAt != null) {
            throw new IllegalStateException("이미 취소된 회차입니다: " + id);
        }
        cancelledAt = Objects.requireNonNull(now, "now");
    }

    /** 취소 시각. 취소되지 않았으면 비어 있다. */
    public Optional<Instant> cancelledAt() {
        return Optional.ofNullable(cancelledAt);
    }

    /** 공연 지연으로 처리하며 적은 실제 시작 시각. 처리하지 않았으면 비어 있다(docs/08 "공연 지연" — 한 회차에 한 번). */
    public Optional<Instant> actualStartedAt() {
        return Optional.ofNullable(actualStartedAt);
    }

    /** 공연 중단으로 처리하며 적은 멈춘 시각. 처리하지 않았으면 비어 있다. 중단한 회차는 취소된 회차가 아니다 — 공연을 한 회차로 남는다. */
    public Optional<Instant> stoppedAt() {
        return Optional.ofNullable(stoppedAt);
    }

    /** 늦게 시작한 시각을 적는다. */
    void recordActualStart(Instant startedAt) {
        if (actualStartedAt != null) {
            throw new IllegalStateException("이미 공연 지연을 처리한 회차입니다: " + id);
        }
        actualStartedAt = Objects.requireNonNull(startedAt, "startedAt");
    }

    /** 멈춘 시각을 적는다. */
    void stop(Instant at) {
        if (stoppedAt != null) {
            throw new IllegalStateException("이미 공연 중단으로 처리한 회차입니다: " + id);
        }
        stoppedAt = Objects.requireNonNull(at, "at");
    }

    boolean hasId(long sessionId) {
        return id != null && id == sessionId;
    }

    /** @return 바뀌었는지 */
    boolean changeTime(TimedSessionTime newTime) {
        Objects.requireNonNull(newTime, "newTime");
        if (time == null) {
            throw new IllegalStateException("종일형 회차는 시간을 갖지 않습니다 — 그 날짜의 운영 시간을 바꿉니다");
        }
        if (newTime.equals(time)) {
            return false;
        }
        time = newTime;
        return true;
    }

    /** @return 바뀌었는지 */
    boolean changePerformers(SessionPerformers newPerformers) {
        if (Objects.equals(newPerformers, performers)) {
            return false;
        }
        performers = newPerformers;
        return true;
    }

    /** @return 바뀌었는지 */
    boolean changePriceAdjustment(SessionPriceAdjustment newPriceAdjustment) {
        Objects.requireNonNull(newPriceAdjustment, "newPriceAdjustment");
        if (newPriceAdjustment.equals(priceAdjustment)) {
            return false;
        }
        priceAdjustment = newPriceAdjustment;
        return true;
    }
}
