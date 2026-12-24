package com.ticketon.application.ticket.port.out;

import com.ticketon.domain.ticket.QrReissueRequest;
import com.ticketon.domain.ticket.QrReissueStatus;
import java.util.Optional;
import java.util.Set;

/** QR 재발행 신청 저장소(docs/07 "QR 재발행"). 지우지 않는다 — 재발행 이력이다. */
public interface QrReissueRequestRepository {

    /** @throws IllegalArgumentException 이미 저장된 신청이면 */
    QrReissueRequest add(QrReissueRequest newRequest);

    Optional<QrReissueRequest> findById(long requestId);

    /** 처리할 때 — 신청 줄을 잠근다. 두 관리자가 함께 처리해도 늦은 쪽은 이미 처리한 신청을 읽는다. */
    Optional<QrReissueRequest> findByIdForUpdate(long requestId);

    /** 처리 결과를 저장한다. */
    void update(QrReissueRequest reviewed);

    /** 그 예매 건에서 {@link QrReissueStatus#REQUESTED 기다리는} 신청에 든 티켓. */
    Set<Long> findRequestedTicketIds(long bookingId);
}
