package com.ticketon.persistence.settlement;

import static com.ticketon.persistence.jooq.Tables.SETTLEMENT;

import com.ticketon.application.settlement.port.out.SettlementRepository;
import com.ticketon.domain.organizer.SettlementAccount;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.Settlement;
import com.ticketon.domain.settlement.SettlementAmounts;
import com.ticketon.persistence.jooq.tables.records.SettlementRecord;
import java.time.ZoneOffset;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 마친 정산 저장 어댑터(settlement — V52). */
@Component
public class SettlementPersistenceAdapter implements SettlementRepository {

    private final DSLContext dsl;

    public SettlementPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<Settlement> findByEventId(long eventId) {
        return dsl.selectFrom(SETTLEMENT).where(SETTLEMENT.EVENT_ID.eq(eventId)).fetchOptional().map(SettlementPersistenceAdapter::toSettlement);
    }

    @Override
    public void add(Settlement settlement) {
        SettlementAmounts amounts = settlement.amounts();
        dsl.insertInto(SETTLEMENT)
                .set(SETTLEMENT.EVENT_ID, settlement.eventId())
                .set(SETTLEMENT.ORGANIZER_ID, settlement.organizerId())
                .set(SETTLEMENT.SALES, amounts.sales().won())
                .set(SETTLEMENT.REFUNDS, amounts.refunds().won())
                .set(SETTLEMENT.COMPENSATION, amounts.compensation().won())
                .set(SETTLEMENT.DELAY_REFUND, amounts.delayRefund().won())
                .set(SETTLEMENT.FEE, amounts.fee().won())
                .set(SETTLEMENT.PREVIOUS_RECEIVABLE, amounts.previousReceivable().won())
                .set(SETTLEMENT.BANK_NAME, settlement.account().bankName())
                .set(SETTLEMENT.ACCOUNT_NUMBER, settlement.account().accountNumber())
                .set(SETTLEMENT.ACCOUNT_HOLDER, settlement.account().accountHolder())
                .set(SETTLEMENT.COMPLETED_AT, settlement.completedAt().atOffset(ZoneOffset.UTC))
                .execute();
    }

    private static Settlement toSettlement(SettlementRecord row) {
        return new Settlement(row.getEventId(), row.getOrganizerId(),
                new SettlementAmounts(Money.of(row.getSales()), Money.of(row.getRefunds()), Money.of(row.getCompensation()),
                        Money.of(row.getDelayRefund()), Money.of(row.getFee()), Money.of(row.getPreviousReceivable())),
                new SettlementAccount(row.getBankName(), row.getAccountNumber(), row.getAccountHolder()), row.getCompletedAt().toInstant());
    }
}
