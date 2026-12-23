package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.EventSalesResult;
import com.ticketon.application.event.port.in.PauseSalesCommand;
import com.ticketon.application.event.port.in.PauseSalesUseCase;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판매 중단 — 규칙은 {@link Event#pauseSales}가 갖고, 잠금 · 저장 · 조작 기록은 {@link EventSalesOperation}이 한다. */
@Service
public class PauseSalesService implements PauseSalesUseCase {

    static final String OPERATION_SUMMARY = "판매 중단";

    private final EventSalesOperation operation;

    public PauseSalesService(EventSalesOperation operation) {
        this.operation = operation;
    }

    @Override
    @Transactional
    public EventSalesResult pause(PauseSalesCommand command) {
        return operation.run(command.actingStaff(), command.eventId(), StaffAction.PAUSE_SALES, OPERATION_SUMMARY,
                EventErrorCode.SALES_NOT_PAUSABLE, (event, schedule, staffAccountId, now) ->
                        event.pauseSales(staffAccountId, command.reason().orElse(null), schedule, now));
    }
}
