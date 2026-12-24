package com.ticketon.application.admin.service;

import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.Settlement;
import com.ticketon.domain.settlement.SettlementAmounts;
import com.ticketon.domain.settlement.SettlementBalance;

/** 정산 완료 메일 — 운영진 모두에게. 미수금이 생겼으면 함께 알린다(docs/12 "주최자 대상"). 계좌번호는 끝 4자리만 싣는다. */
final class SettlementCompletedNotice {

    private SettlementCompletedNotice() {
    }

    static SendNotificationCommand of(String eventTitle, Settlement settlement) {
        SettlementAmounts amounts = settlement.amounts();
        SettlementBalance balance = amounts.balance();
        StringBuilder text = new StringBuilder("'%s' 정산을 완료했습니다.\n\n".formatted(eventTitle));
        text.append("순매출: ").append(won(amounts.netSales())).append('\n');
        appendDeduction(text, "배상", amounts.compensation());
        appendDeduction(text, "지연 환급", amounts.delayRefund());
        appendDeduction(text, "이전 미수금", amounts.previousReceivable());
        if (balance.isNegative()) {
            text.append("정산액: −").append(won(balance.shortfall())).append("\n\n")
                    .append("관객에게 돌려드린 돈이 순매출보다 많아 미수금 ").append(won(balance.shortfall())).append("이 생겼습니다. ")
                    .append("다음 행사 정산에서 자동으로 빼며, 그 전에 직접 내실 수도 있습니다. 미수금이 있으면 주최자를 닫을 수 없습니다.\n");
        } else {
            text.append("정산액: ").append(won(balance.payout())).append('\n');
            if (!balance.payout().isZero()) {
                text.append("받는 계좌: ").append(settlement.account().bankName()).append(' ')
                        .append(settlement.account().maskedAccountNumber()).append('\n');
            }
        }
        return new SendNotificationCommand(NotificationRecipient.organizer(settlement.organizerId()), NotificationKind.SETTLEMENT_COMPLETED,
                new NotificationContent("'%s' 정산이 완료되었습니다".formatted(eventTitle), text.toString()));
    }

    private static void appendDeduction(StringBuilder text, String label, Money amount) {
        if (!amount.isZero()) {
            text.append(label).append(": −").append(won(amount)).append('\n');
        }
    }

    private static String won(Money amount) {
        return "%,d원".formatted(amount.won());
    }
}
