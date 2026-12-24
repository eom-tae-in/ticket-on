package com.ticketon.application.organizer.port.out;

import com.ticketon.domain.organizer.OrganizerSuspension;
import java.util.List;
import java.util.Optional;

/** 주최자 정지 기록 저장소 — 나가는 포트. 고치기 전에 주최자 줄을 잠근다. */
public interface OrganizerSuspensionRepository {

    void add(OrganizerSuspension newSuspension);

    /** 지금 걸려 있는 정지. */
    Optional<OrganizerSuspension> findActive(long organizerId);

    /** 지난 정지까지 — 건 순서. */
    List<OrganizerSuspension> findByOrganizerId(long organizerId);

    void saveEnd(OrganizerSuspension ended);
}
