package com.ticketon.domain.settlement;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.organizer.SettlementAccount;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 마친 정산 — 관리자가 정산 완료를 누른 때의 금액과 받는 계좌를 그대로 남긴다. 뒤에 주최자가 계좌를 바꿔도 이 건은 바뀌지 않는다(docs/11 "정산 계좌
 * 변경"). 마치기 전의 정산은 저장하지 않는다. 행사가 끝났는데 이 기록이 없으면 정산 대기다.
 *
 * @param eventId     정산한 행사
 * @param organizerId 그 행사의 주최자
 * @param amounts     그때의 금액
 * @param account     그때의 정산 계좌
 * @param completedAt 정산 완료를 누른 시각
 */
public record Settlement(long eventId, long organizerId, SettlementAmounts amounts, SettlementAccount account, Instant completedAt) {

    public Settlement {
        Objects.requireNonNull(amounts, "amounts");
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(completedAt, "completedAt");
    }

    /**
     * 정산을 마친다. 주최자에게 남아 있던 미수금은 모두 이 정산에서 빼서 닫고, 그래도 마이너스면 모자란 돈 전부가 새 미수금 하나가 된다.
     * <pre>
     * 앞 행사 미수금 40,000원 · 이번 순매출 100,000원 → 60,000원 송금, 미수금 없음
     * 앞 행사 미수금 40,000원 · 이번 순매출  10,000원 → 새 미수금 30,000원
     * </pre>
     *
     * @param amounts              정산 금액. 이전 미수금은 {@code openReceivables}의 합이다
     * @param openReceivables      그 주최자의 갚지 않은 미수금 전부
     * @param compensationUndecided 불가항력 확인이 끝나지 않은 취소가 있는지
     * @return 마친 정산과 새로 생긴 미수금
     * @throws RuleViolationException 배상이 정해지지 않았으면({@link SettlementErrorCode#COMPENSATION_UNDECIDED})
     */
    public static Completion complete(long eventId, long organizerId, SettlementAmounts amounts, SettlementAccount account,
            List<OrganizerReceivable> openReceivables, boolean compensationUndecided, Instant now) {
        if (compensationUndecided) {
            throw new RuleViolationException(SettlementErrorCode.COMPENSATION_UNDECIDED, "행사 " + eventId);
        }
        if (!OrganizerReceivable.totalOf(openReceivables).equals(amounts.previousReceivable())) {
            throw new IllegalArgumentException("이전 미수금이 남은 미수금의 합과 다릅니다: 행사 " + eventId);
        }
        openReceivables.forEach(receivable -> receivable.deduct(eventId, now));
        SettlementBalance balance = amounts.balance();
        return new Completion(new Settlement(eventId, organizerId, amounts, account, now), balance.isNegative()
                ? Optional.of(OrganizerReceivable.arise(organizerId, eventId, balance.shortfall(), now))
                : Optional.empty());
    }

    /**
     * 정산을 마친 결과.
     *
     * @param settlement    마친 정산
     * @param newReceivable 정산액이 마이너스여서 생긴 미수금
     */
    public record Completion(Settlement settlement, Optional<OrganizerReceivable> newReceivable) {
    }
}
