package com.ticketon.domain.booking;

import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.pricing.TicketBeforeDiscount;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 선점에 담긴 티켓 한 장 — 자리와 잠근 가격. 몫이 2장만 남았는데 4매를 담으면 장마다 금액이 다르므로(35,000 · 35,000 · 50,000 · 50,000원, docs/05
 * "조기예매가 섞이면") 장마다 따로 갖는다. 묶음권은 회차가 여럿이어도 한 장이다.
 *
 * @param zoneId                   구역
 * @param seatId                   지정석이면 좌석. 수량형 · 묶음권이면 비어 있다
 * @param basePrice                담은 순간의 기본 가격(회차 가격 또는 묶음권 가격), 1원 이상. 뒤에 주최자가 가격을 바꿔도 그대로다
 * @param earlyBird                받은 조기예매 몫. 정가면 비어 있다
 * @param regularPriceConfirmation 정가로 진행할지 물었는지. 몫을 받았으면 물을 것이 없다
 */
public record HeldTicket(long zoneId, OptionalLong seatId, Money basePrice, Optional<HeldEarlyBird> earlyBird,
        RegularPriceConfirmation regularPriceConfirmation) {

    public HeldTicket {
        Objects.requireNonNull(seatId, "seatId");
        Objects.requireNonNull(basePrice, "basePrice");
        Objects.requireNonNull(earlyBird, "earlyBird");
        Objects.requireNonNull(regularPriceConfirmation, "regularPriceConfirmation");
        if (zoneId < 1 || (seatId.isPresent() && seatId.getAsLong() < 1)) {
            throw new IllegalArgumentException("구역 · 좌석 id는 1 이상이어야 합니다: 구역 " + zoneId + ", 좌석 " + seatId);
        }
        if (basePrice.isZero()) {
            throw new IllegalArgumentException("기본 가격은 1원 이상이어야 합니다");
        }
        if (earlyBird.isPresent() && regularPriceConfirmation != RegularPriceConfirmation.NOT_NEEDED) {
            throw new IllegalArgumentException("조기예매 몫을 받은 티켓은 정가를 확인하지 않습니다: " + regularPriceConfirmation);
        }
    }

    /** 지금 내야 할 가격 — 쿠폰을 넣기 전. 좌석 선택 화면의 선택 목록과 합계에 보인다. */
    public Money price() {
        return earlyBird.map(held -> held.discount().applyTo(basePrice)).orElse(basePrice);
    }

    /** 가격 계산({@link com.ticketon.domain.pricing.BookingPrice})에 넘길 할인 전 티켓. */
    public TicketBeforeDiscount beforeDiscount() {
        return new TicketBeforeDiscount(basePrice, earlyBird.map(HeldEarlyBird::discount));
    }

    /** 정가로 진행할지 답을 기다리는지. */
    public boolean awaitsRegularPriceConfirmation() {
        return regularPriceConfirmation == RegularPriceConfirmation.AWAITING;
    }

    boolean isSeat(long seatIdToCheck) {
        return seatId.isPresent() && seatId.getAsLong() == seatIdToCheck;
    }

    HeldTicket withEarlyBird(HeldEarlyBird held) {
        return new HeldTicket(zoneId, seatId, basePrice, Optional.of(held), RegularPriceConfirmation.NOT_NEEDED);
    }

    HeldTicket atRegularPrice(RegularPriceConfirmation confirmation) {
        return new HeldTicket(zoneId, seatId, basePrice, Optional.empty(), confirmation);
    }
}
