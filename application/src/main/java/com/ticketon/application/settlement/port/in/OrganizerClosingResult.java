package com.ticketon.application.settlement.port.in;

import com.ticketon.application.settlement.query.UnsettledEvent;
import com.ticketon.domain.pricing.Money;
import java.util.List;
import java.util.Objects;

/**
 * 주최자를 닫을 수 있는지. 둘 다 비어 있어야 닫는다.
 *
 * @param unsettledEvents 정산이 끝나지 않은 행사
 * @param openReceivable  내지 않은 미수금의 합
 */
public record OrganizerClosingResult(List<UnsettledEvent> unsettledEvents, Money openReceivable) {

    public OrganizerClosingResult {
        unsettledEvents = List.copyOf(unsettledEvents);
        Objects.requireNonNull(openReceivable, "openReceivable");
    }

    public boolean closable() {
        return unsettledEvents.isEmpty() && openReceivable.won() == 0;
    }
}
