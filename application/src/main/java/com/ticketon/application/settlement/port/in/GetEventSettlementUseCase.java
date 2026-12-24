package com.ticketon.application.settlement.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;

/** 주최자 정산 화면(docs/11 "정산"). */
public interface GetEventSettlementUseCase {

    /**
     * @throws com.ticketon.domain.error.PermissionDeniedException 그 주최자의 운영진이 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없거나 다른 주최자의 행사면
     */
    EventSettlementResult get(ActingStaff actingStaff, long eventId);
}
