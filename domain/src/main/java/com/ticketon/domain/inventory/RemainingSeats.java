package com.ticketon.domain.inventory;

import com.ticketon.domain.policy.Percent;
import com.ticketon.domain.policy.QuantityPolicy;
import com.ticketon.domain.policy.QuantityThreshold;
import java.util.Collection;
import java.util.Objects;

/**
 * 잔여 — 남은 자리와 전체 자리(docs/13 "잔여 좌석 표시"). 매진 · 매진 임박을 여기서 판정한다({@link #badge}).
 * <ul>
 *   <li><b>매진</b> — 잔여 0. 상태가 아니라 잔여가 0인 순간의 표시다(docs/04 "'매진'은 상태가 아닙니다").</li>
 *   <li><b>매진 임박</b> — 잔여 10% 이하, 또는 잔여 10석 이하이면서 절반 이상 팔림({@link QuantityPolicy#REMAINING_SEATS_BADGE},
 *       {@link QuantityPolicy#REMAINING_SEATS_BADGE_SOLD_SHARE}). 둘 중 하나만 맞아도 임박이다. 비율은 반올림하기 전으로 본다: 200석에
 *       20석 남으면(10%) 임박, 21석 남으면(10.5%) 아니다.</li>
 * </ul>
 * 분모(전체)는 그 단위의 자리 전부다 — 수량형은 정원, 지정형은 그 구역에 배정된 활성 좌석 수이고, 판매 제외 좌석 · 관계자 확보분도 든다(docs/13
 * "잔여 좌석 표시", docs/99 C "잔여 배지").
 * <p>
 * "절반 이상 팔림"은 정원이 작은 구역이 처음부터 임박이 되지 않게 하는 조건이다 — 정원 8석 VIP 구역은 한 장도 안 팔려도 10석 이하다. 남지 않은
 * 자리 가운데 판매 · 선점만 팔린 것으로 세고, 절반은 <b>관객에게 파는 자리</b>(전체 − 판매 제외 · 관계자 확보분) 가운데서 본다(docs/13 "'절반'은
 * 관객에게 파는 자리 가운데서 셉니다", docs/99 D "매진 임박의 '절반'"). 8석 중 4석을 관계자석으로 빼 두고 남은 4석이 한 장도 안 팔렸는데 임박이면
 * 거짓 재촉이다.
 * <p>
 * 회차의 잔여는 그 회차 모든 구역을 더해 본다({@link #plus}, {@link #sum}). 목록 카드는 회차마다의 표시로 정한다
 * ({@link RemainingSeatsBadge#forEventCard}).
 *
 * @param remaining 남은 자리 (0 이상, 전체 이하)
 * @param total     전체 자리 (0 이상)
 * @param withheld  관객에게 팔지 않는 자리 — 판매 제외 · 관계자 확보 · 초대 발권 (0 이상, 잔여와 더해 전체 이하)
 */
public record RemainingSeats(int remaining, int total, int withheld) {

    private static final long PERCENT = 100;

    /**
     * @throws IllegalArgumentException 음수이거나, 남은 자리와 관객에게 팔지 않는 자리를 더해 전체보다 많으면
     */
    public RemainingSeats {
        if (remaining < 0 || total < 0 || withheld < 0) {
            throw new IllegalArgumentException("잔여 · 전체 · 팔지 않는 자리는 0 이상이어야 합니다: 잔여 " + remaining + ", 전체 " + total
                    + ", 팔지 않는 자리 " + withheld);
        }
        if (remaining > total) {
            throw new IllegalArgumentException("잔여가 전체보다 많을 수 없습니다: 잔여 " + remaining + ", 전체 " + total);
        }
        if (withheld > total - remaining) {
            throw new IllegalArgumentException("잔여와 팔지 않는 자리의 합이 전체보다 많을 수 없습니다: 잔여 " + remaining + ", 팔지 않는 자리 "
                    + withheld + ", 전체 " + total);
        }
    }

    /** 모든 자리를 관객에게 파는 잔여 — 판매 제외 · 관계자 확보분이 없다. */
    public static RemainingSeats of(int remaining, int total) {
        return new RemainingSeats(remaining, total, 0);
    }

    /** 판매 제외 · 관계자 확보분이 있는 잔여. */
    public static RemainingSeats of(int remaining, int total, int withheld) {
        return new RemainingSeats(remaining, total, withheld);
    }

    /** 여러 잔여를 더한다. 비어 있으면 잔여 0 / 전체 0이다. */
    public static RemainingSeats sum(Collection<RemainingSeats> parts) {
        Objects.requireNonNull(parts, "parts");
        return parts.stream().reduce(new RemainingSeats(0, 0, 0), RemainingSeats::plus);
    }

    /** 남은 자리끼리, 전체끼리, 팔지 않는 자리끼리 더한다. */
    public RemainingSeats plus(RemainingSeats other) {
        Objects.requireNonNull(other, "other");
        return new RemainingSeats(Math.addExact(remaining, other.remaining), Math.addExact(total, other.total),
                Math.addExact(withheld, other.withheld));
    }

    /** 매진인지 — 잔여 0. 팔 자리가 처음부터 없어도(전체 0) 매진으로 본다. */
    public boolean isSoldOut() {
        return remaining == 0;
    }

    /** 매진 임박인지 — 매진이 아니고, 전체의 10% 이하이거나 10석 이하이면서 절반 이상 팔림. */
    public boolean isAlmostSoldOut() {
        if (isSoldOut()) {
            return false;
        }
        QuantityThreshold line = QuantityPolicy.REMAINING_SEATS_BADGE;
        boolean withinPercent = remaining * PERCENT <= (long) total * line.percentOfTotal().value();
        boolean fewAndMostlySold = remaining <= line.count() && isSoldAtLeast(QuantityPolicy.REMAINING_SEATS_BADGE_SOLD_SHARE);
        return withinPercent || fewAndMostlySold;
    }

    private boolean isSoldAtLeast(Percent share) {
        long forAudience = (long) total - withheld;
        long sold = forAudience - remaining;
        return sold * PERCENT >= forAudience * share.value();
    }

    /** 잔여 표시 — 매진 · 매진 임박 · 표시 없음. */
    public RemainingSeatsBadge badge() {
        if (isSoldOut()) {
            return RemainingSeatsBadge.SOLD_OUT;
        }
        return isAlmostSoldOut() ? RemainingSeatsBadge.ALMOST_SOLD_OUT : RemainingSeatsBadge.NONE;
    }
}
