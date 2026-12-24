package com.ticketon.domain.booking;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.AgeRestriction;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.SeatAttribute;
import com.ticketon.domain.policy.CancellationFeeTier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 이 예매에서 받아야 하는 확인과 화면에 보일 문구. 해당하는 항목은 모두 필수다(docs/01 "약관과 동의 — 예매 시").
 *
 * @param required 받을 확인 — 화면에 보일 차례
 */
public record BookingConsents(List<RequiredConsent> required) {

    public BookingConsents {
        required = List.copyOf(required);
    }

    /**
     * @param seatAttributes 고른 좌석들의 속성. 수량형이면 비어 있다
     */
    public static BookingConsents of(CancellationPolicy cancellationPolicy, AgeRestriction ageRestriction, Set<SeatAttribute> seatAttributes) {
        List<RequiredConsent> required = new ArrayList<>();
        required.add(new RequiredConsent(BookingConsentItem.CANCELLATION_POLICY,
                "취소·환불 규정을 확인했습니다 (" + summaryOf(cancellationPolicy) + ")"));
        if (ageRestriction.isRestricted()) {
            required.add(new RequiredConsent(BookingConsentItem.AGE_RESTRICTION, "본인은 만 " + ageRestriction.minimumAge()
                    + "세 이상이며, 현장에서 신분증 확인 후 미달 시 입장이 거부되고 환불되지 않음에 동의합니다"));
        }
        if (seatAttributes.contains(SeatAttribute.RESTRICTED_VIEW)) {
            required.add(new RequiredConsent(BookingConsentItem.RESTRICTED_VIEW_SEAT, "이 좌석은 무대 일부가 보이지 않을 수 있음을 확인했습니다"));
        }
        if (seatAttributes.contains(SeatAttribute.WHEELCHAIR)) {
            required.add(new RequiredConsent(BookingConsentItem.WHEELCHAIR_SEAT, "휠체어 이용자용 좌석입니다. 휠체어 이용자 또는 동반인입니다"));
        }
        return new BookingConsents(required);
    }

    /**
     * 하나라도 빠졌으면 결제로 갈 수 없다.
     *
     * @throws RuleViolationException 빠진 확인이 있으면({@link BookingErrorCode#BOOKING_CONSENT_MISSING})
     */
    public void requireAllIn(Set<BookingConsentItem> agreed) {
        List<BookingConsentItem> missing = required.stream().map(RequiredConsent::item).filter(item -> !agreed.contains(item)).toList();
        if (!missing.isEmpty()) {
            throw new RuleViolationException(BookingErrorCode.BOOKING_CONSENT_MISSING, "빠진 확인 " + missing);
        }
    }

    /** "관람일 10일 전까지 공제 없음, 이후 10~90%" — 주최자가 규정을 더 너그럽게 바꿨으면 그 규정대로 적는다. */
    private static String summaryOf(CancellationPolicy policy) {
        List<CancellationFeeTier> farthestFirst = policy.tiers();
        CancellationFeeTier farthest = farthestFirst.getFirst();
        boolean startsFree = farthest.deductionRate().value() == 0;
        if (startsFree && farthestFirst.size() == 1) {
            return "공제 없음";
        }
        int lowest = farthestFirst.get(startsFree ? 1 : 0).deductionRate().value();
        int highest = farthestFirst.getLast().deductionRate().value();
        String rates = lowest == highest ? lowest + "%" : lowest + "~" + highest + "%";
        return startsFree ? "관람일 " + farthest.fromDaysBefore() + "일 전까지 공제 없음, 이후 " + rates : "공제 " + rates;
    }

    /**
     * 받을 확인 하나.
     *
     * @param item 항목
     * @param text 체크박스 옆에 보일 문구
     */
    public record RequiredConsent(BookingConsentItem item, String text) {
    }
}
