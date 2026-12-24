package com.ticketon.domain.booking;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.domain.booking.BookingConsents.RequiredConsent;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.AgeRestriction;
import com.ticketon.domain.event.CancellationPolicy;
import com.ticketon.domain.event.SeatAttribute;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("예매할 때 받는 확인")
class BookingConsentsTest {

    @Test
    @DisplayName("취소 규정은 늘 받고, 나머지는 해당할 때만 받는다")
    void onlyWhatApplies() {
        assertThat(items(BookingConsents.of(CancellationPolicy.standard(), AgeRestriction.none(), Set.of(SeatAttribute.GENERAL))))
                .containsExactly(BookingConsentItem.CANCELLATION_POLICY);
        assertThat(items(BookingConsents.of(CancellationPolicy.standard(), AgeRestriction.atLeast(19),
                Set.of(SeatAttribute.RESTRICTED_VIEW, SeatAttribute.WHEELCHAIR)))).containsExactly(BookingConsentItem.values());
    }

    @Test
    @DisplayName("문구에 그 행사의 나이와 취소 규정이 들어간다")
    void texts() {
        List<String> texts = BookingConsents.of(CancellationPolicy.standard(), AgeRestriction.atLeast(19), Set.of()).required().stream()
                .map(RequiredConsent::text).toList();

        assertThat(texts).containsExactly("취소·환불 규정을 확인했습니다 (관람일 10일 전까지 공제 없음, 이후 10~90%)",
                "본인은 만 19세 이상이며, 현장에서 신분증 확인 후 미달 시 입장이 거부되고 환불되지 않음에 동의합니다");
    }

    @Test
    @DisplayName("시야제한석 확인이 빠지면 결제로 가지 못한다")
    void missingConsent() {
        BookingConsents consents = BookingConsents.of(CancellationPolicy.standard(), AgeRestriction.none(),
                Set.of(SeatAttribute.RESTRICTED_VIEW));

        assertThatThrownBy(() -> consents.requireAllIn(EnumSet.of(BookingConsentItem.CANCELLATION_POLICY)))
                .isInstanceOfSatisfying(RuleViolationException.class,
                        refused -> assertThat(refused.errorCode()).isEqualTo(BookingErrorCode.BOOKING_CONSENT_MISSING));
        assertThatCode(() -> consents.requireAllIn(EnumSet.allOf(BookingConsentItem.class))).doesNotThrowAnyException();
    }

    private static List<BookingConsentItem> items(BookingConsents consents) {
        return consents.required().stream().map(RequiredConsent::item).toList();
    }
}
