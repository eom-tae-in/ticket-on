package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.OrganizerDirectoryFilter;
import com.ticketon.application.admin.query.OrganizerDirectoryPage;
import com.ticketon.application.admin.query.OrganizerDossier;
import java.util.Optional;

/** 관리자 주최자 목록과 상세 — 읽기 전용 나가는 포트. */
public interface OrganizerDirectoryQueryPort {

    /**
     * 최근에 만들어진 주최자부터.
     *
     * @param keyword 주최자 이름의 일부나 지금 소유자의 이메일 전체. 없으면 null
     */
    OrganizerDirectoryPage find(OrganizerDirectoryFilter filter, String keyword, int offset, int limit);

    /** 심사 중인 주최자면 비어 있다. */
    Optional<OrganizerDossier> findDossier(long organizerId, int recentOperations);
}
