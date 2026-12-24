package com.ticketon.application.pricing.port.out;

import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.domain.pricing.Coupon;
import com.ticketon.domain.pricing.CouponCode;
import com.ticketon.domain.pricing.Discount;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 쿠폰 저장소 — 나가는 포트. 한 행사의 쿠폰을 함께 읽는다 — 한 행사 안에서 코드가 겹치지 않는지 행사의 쿠폰 전체를 본다({@link Coupon#issueAmong}).
 * 지우지 않은 쿠폰끼리는 표의 유일 색인도 코드 겹침을 막는다.
 * <p>
 * <b>주최자의 저장은 사용 수와 코드를 쓰지 않는다.</b> {@link #update}는 설정(할인 · 전체 사용 가능 횟수 · 1인 1회 · 유효 기간)만 쓴다 — 코드는 발급한
 * 뒤 바꾸지 않고(docs/99 C), 사용 수는 예매가 "사용 수 + 1 ≤ 전체 횟수"인 한 문장으로 늘린다({@link #use}).
 * <p>
 * <b>지운 쿠폰은 줄을 남긴다</b> — 쿠폰 사용과 티켓이 받은 할인이 원래 쿠폰을 가리킨다. 다시 읽을 때는 담지 않고, 그 코드는 새 쿠폰이 다시 쓸 수
 * 있다.
 * <p>
 * <b>잠금 — 행사 줄 다음이다</b>({@link EventRepository#findByIdForUpdate}). 같은 행사의 쿠폰 발급끼리는 행사 줄에서 차례로 처리되어, 뒤의 발급이 앞의
 * 쿠폰을 읽고 코드 겹침을 본다.
 */
public interface CouponRepository {

    /** 그 행사의 지우지 않은 쿠폰 — 발급한 순서. 없으면 비어 있다. 행사가 있는지는 보지 않는다. */
    List<Coupon> findByEventId(long eventId);

    /**
     * 새 쿠폰을 넣는다 — 사용 수 0.
     *
     * @return id가 붙은 쿠폰
     * @throws IllegalArgumentException 이미 id가 있으면
     */
    Coupon add(Coupon coupon);

    /**
     * 저장된 쿠폰의 설정을 지금 값으로 쓴다. 코드와 사용 수는 쓰지 않는다.
     *
     * @throws IllegalArgumentException id가 없거나, 표에 없거나 지운 쿠폰이면 — 아무것도 쓰지 않는다
     */
    void update(Coupon coupon);

    /**
     * 쿠폰을 지운다 — 줄에 지운 시각을 적는다.
     *
     * @throws IllegalArgumentException 그 행사의 지우지 않은 쿠폰이 아니면
     */
    void remove(long eventId, long couponId, Instant now);

    /** 그 행사의 지우지 않은 쿠폰을 코드로 찾는다. */
    Optional<Coupon> findByCode(long eventId, CouponCode code);

    /** 이 관객이 이 쿠폰을 쓴 예매가 아직 살아 있는지 — 돌려준 사용은 세지 않는다({@link Coupon#checkAvailableTo}). */
    boolean isUsedBy(long couponId, long audienceAccountId);

    /**
     * 예매 건 하나가 쿠폰을 쓴다 — 남은 횟수가 있을 때만 사용 수를 하나 늘리고 쓴 줄을 남긴다. 동시에 마지막 한 번을 쓰려는 두 사람 가운데 한 명만 된다.
     *
     * @param discount 가격을 계산한 할인 — 쓴 때의 할인으로 남긴다
     * @return 썼는지 — 그 사이 횟수를 다 썼거나 주최자가 지웠으면 false
     */
    boolean use(long couponId, Discount discount, long audienceAccountId, long bookingId, Instant now);

    /** 그 예매 건이 쓴 쿠폰의, 쓴 때의 할인 — 돌려줬거나 쓰지 않았으면 비어 있다. 주최자가 그 뒤 쿠폰 할인을 바꿔도 그대로다. */
    Optional<Discount> findUsedDiscount(long bookingId);

    /** 그 예매 건이 쓴 쿠폰을 돌려준다 — 사용 수를 하나 줄이고 쓴 줄에 돌려준 시각을 적는다. 쓴 쿠폰이 없거나 이미 돌려줬으면 그대로 둔다. */
    void returnUse(long bookingId, Instant now);
}
