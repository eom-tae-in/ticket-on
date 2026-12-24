package com.ticketon.application.organizer.port.out;

import com.ticketon.domain.organizer.OrganizerInformationRequest;
import java.util.Optional;

/** 비사업자 주최자 정보 제공 요청 저장소 — 나가는 포트. */
public interface OrganizerInformationRequestRepository {

    /** @return id가 붙은 요청 */
    OrganizerInformationRequest add(OrganizerInformationRequest newRequest);

    Optional<OrganizerInformationRequest> findById(long id);

    Optional<OrganizerInformationRequest> findByIdForUpdate(long id);

    /** 처리 결과를 쓴다. */
    void update(OrganizerInformationRequest closedRequest);
}
