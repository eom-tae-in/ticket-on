package com.ticketon.domain.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.organizer.SettlementAccount;
import com.ticketon.domain.pricing.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("정산 (docs/11)")
class SettlementTest {

    private static final SettlementAccount ACCOUNT = new SettlementAccount("새벽은행", "110-123-456789", "박정훈");
    private static final Instant NOW = Instant.parse("2026-12-24T03:00:00Z");

    private static SettlementAmounts amounts(long sales, long refunds, long compensation, long delayRefund, long previousReceivable) {
        return SettlementAmounts.of(Money.of(sales), Money.of(refunds), Money.of(compensation), Money.of(delayRefund),
                Money.of(previousReceivable));
    }

    private static Settlement.Completion complete(SettlementAmounts amounts, List<OrganizerReceivable> open) {
        return Settlement.complete(7, 3, amounts, ACCOUNT, open, false, NOW);
    }

    private static OrganizerReceivable receivable(long amount) {
        return OrganizerReceivable.restore(9, 3, 5, Money.of(amount), Instant.parse("2026-12-01T03:00:00Z"), ReceivableStatus.OPEN, null, null,
                null);
    }

    private static void assertRejected(ThrowingCallable action, SettlementErrorCode code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(DomainException.class,
                exception -> assertThat(exception.errorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("회차 하나를 취소해 나간 배상 36,000원과 지연 환급을 순매출에서 뺀다")
    void compensationIsDeducted() {
        SettlementAmounts amounts = amounts(1_000_000, 360_000, 36_000, 4_000, 0);

        assertThat(amounts.netSales()).isEqualTo(Money.of(640_000));
        assertThat(amounts.balance()).isEqualTo(new SettlementBalance(600_000));
        Settlement.Completion completion = complete(amounts, List.of());
        assertThat(completion.newReceivable()).isEmpty();
        assertThat(completion.settlement().account()).isEqualTo(ACCOUNT);
    }

    @Test
    @DisplayName("전원 환불하고 배상한 행사는 마이너스이고 모자란 돈이 미수금이 된다")
    void fullRefundLeavesReceivable() {
        SettlementAmounts amounts = amounts(400_000, 400_000, 40_000, 0, 0);

        assertThat(amounts.balance().payout()).isEqualTo(Money.ZERO);
        assertThat(complete(amounts, List.of()).newReceivable()).hasValueSatisfying(receivable -> {
            assertThat(receivable.amount()).isEqualTo(Money.of(40_000));
            assertThat(receivable.eventId()).isEqualTo(7);
            assertThat(receivable.status()).isEqualTo(ReceivableStatus.OPEN);
        });
    }

    @Test
    @DisplayName("다음 정산이 미수금을 빼고, 그래도 모자라면 남은 돈이 새 미수금 하나가 된다")
    void nextSettlementDeductsReceivable() {
        OrganizerReceivable previous = receivable(40_000);
        Settlement.Completion enough = complete(amounts(100_000, 0, 0, 0, 40_000), List.of(previous));

        assertThat(enough.settlement().amounts().balance().payout()).isEqualTo(Money.of(60_000));
        assertThat(enough.newReceivable()).isEmpty();
        assertThat(previous.status()).isEqualTo(ReceivableStatus.DEDUCTED);
        assertThat(previous.deductedEventId()).hasValue(7);

        assertThat(complete(amounts(10_000, 0, 0, 0, 40_000), List.of(receivable(40_000))).newReceivable())
                .hasValueSatisfying(left -> assertThat(left.amount()).isEqualTo(Money.of(30_000)));
    }

    @Test
    @DisplayName("불가항력 확인이 끝나지 않았으면 완료할 수 없고 미수금도 그대로다")
    void undecidedCompensationBlocks() {
        OrganizerReceivable previous = receivable(40_000);

        assertRejected(() -> Settlement.complete(7, 3, amounts(100_000, 0, 0, 0, 40_000), ACCOUNT, List.of(previous), true, NOW),
                SettlementErrorCode.COMPENSATION_UNDECIDED);
        assertThat(previous.status()).isEqualTo(ReceivableStatus.OPEN);
    }

    @Test
    @DisplayName("납부 확인은 한 번이고, 입금일은 미수금이 생긴 날부터 오늘까지다")
    void paymentConfirmation() {
        OrganizerReceivable receivable = receivable(40_000);

        assertRejected(() -> receivable.confirmPayment(LocalDate.of(2026, 11, 30), NOW), SettlementErrorCode.RECEIVABLE_PAID_ON_OUT_OF_RANGE);
        assertRejected(() -> receivable.confirmPayment(LocalDate.of(2026, 12, 25), NOW), SettlementErrorCode.RECEIVABLE_PAID_ON_OUT_OF_RANGE);
        receivable.confirmPayment(LocalDate.of(2026, 12, 20), NOW);
        assertThat(receivable.status()).isEqualTo(ReceivableStatus.PAID);
        assertThat(receivable.paidOn()).hasValue(LocalDate.of(2026, 12, 20));
        assertRejected(() -> receivable.confirmPayment(LocalDate.of(2026, 12, 20), NOW), SettlementErrorCode.RECEIVABLE_ALREADY_CLOSED);
    }

    @Test
    @DisplayName("예정일은 주말과 공휴일을 건너뛴 영업일 7일이다")
    void deadline() {
        BusinessDayCalculator calculator = new BusinessDayCalculator(Set.of(LocalDate.of(2026, 12, 25), LocalDate.of(2027, 1, 1))::contains);
        SettlementDeadline deadline = SettlementDeadline.of(LocalDate.of(2026, 12, 20), calculator);

        assertThat(deadline.dueDate()).isEqualTo(LocalDate.of(2026, 12, 30));
        assertThat(deadline.isApproaching(LocalDate.of(2026, 12, 28), calculator)).isFalse();
        assertThat(deadline.isApproaching(LocalDate.of(2026, 12, 29), calculator)).isTrue();
        assertThat(deadline.isApproaching(LocalDate.of(2027, 1, 4), calculator)).isTrue();
    }
}
