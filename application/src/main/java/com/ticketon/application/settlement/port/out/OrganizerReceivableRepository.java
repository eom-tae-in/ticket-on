package com.ticketon.application.settlement.port.out;

import com.ticketon.domain.settlement.OrganizerReceivable;
import java.util.List;
import java.util.Optional;

/** 주최자 미수금의 저장소. 고치는 흐름은 주최자 줄을 먼저 잠근다. */
public interface OrganizerReceivableRepository {

    Optional<OrganizerReceivable> findById(long receivableId);

    /** 아직 받지 못한 미수금, 생긴 순. */
    List<OrganizerReceivable> findOpenByOrganizerId(long organizerId);

    void add(OrganizerReceivable receivable);

    /** 닫은 것을 저장한다. */
    void saveClosed(OrganizerReceivable receivable);
}
