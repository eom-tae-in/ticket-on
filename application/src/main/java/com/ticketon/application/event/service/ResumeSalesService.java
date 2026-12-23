package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.EventSalesResult;
import com.ticketon.application.event.port.in.ResumeSalesCommand;
import com.ticketon.application.event.port.in.ResumeSalesUseCase;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 판매 재개 — 규칙은 {@link Event#resumeSales}가 갖고, 잠금 · 저장 · 조작 기록은 {@link EventSalesOperation}이 한다. */
@Service
public class ResumeSalesService implements ResumeSalesUseCase {

    static final String OPERATION_SUMMARY = "판매 재개";

    private final EventSalesOperation operation;

    public ResumeSalesService(EventSalesOperation operation) {
        this.operation = operation;
    }

    @Override
    @Transactional
    public EventSalesResult resume(ResumeSalesCommand command) {
        return operation.run(command.actingStaff(), command.eventId(), StaffAction.RESUME_SALES, OPERATION_SUMMARY,
                EventErrorCode.SALES_NOT_PAUSED, (event, schedule, staffAccountId, now) -> event.resumeSales(schedule, now));
    }
}
