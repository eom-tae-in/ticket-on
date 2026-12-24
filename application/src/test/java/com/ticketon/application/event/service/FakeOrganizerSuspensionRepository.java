package com.ticketon.application.event.service;

import com.ticketon.application.organizer.port.out.OrganizerSuspensionRepository;
import com.ticketon.domain.organizer.OrganizerSuspension;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 메모리 주최자 정지 저장소 — 지금 걸려 있는 정지만 담는다. */
final class FakeOrganizerSuspensionRepository implements OrganizerSuspensionRepository {

    private final Map<Long, OrganizerSuspension> active = new LinkedHashMap<>();

    @Override
    public void add(OrganizerSuspension newSuspension) {
        active.put(newSuspension.organizerId(), newSuspension);
    }

    @Override
    public Optional<OrganizerSuspension> findActive(long organizerId) {
        return Optional.ofNullable(active.get(organizerId));
    }

    @Override
    public List<OrganizerSuspension> findByOrganizerId(long organizerId) {
        return findActive(organizerId).stream().toList();
    }

    @Override
    public void saveEnd(OrganizerSuspension ended) {
        active.remove(ended.organizerId());
    }
}
