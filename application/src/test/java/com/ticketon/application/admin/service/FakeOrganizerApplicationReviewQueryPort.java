package com.ticketon.application.admin.service;

import com.ticketon.application.admin.port.out.OrganizerApplicationReviewQueryPort;
import com.ticketon.application.admin.query.OrganizerApplicant;
import com.ticketon.application.admin.query.ReopeningHistory;
import com.ticketon.application.admin.query.SimilarClosedOrganizer;
import com.ticketon.domain.organizer.OrganizerName;
import java.time.Instant;
import java.util.List;

/** 이력 세탁 대조 — 정해 둔 닫힌 주최자를 돌려주고, 무엇으로 찾았는지(신청한 사람 · 이름) 기억한다. */
final class FakeOrganizerApplicationReviewQueryPort implements OrganizerApplicationReviewQueryPort {

    static final OrganizerApplicant APPLICANT = new OrganizerApplicant("느린오후", Instant.parse("2026-10-13T00:00:00Z"));

    private List<SimilarClosedOrganizer> similarClosedOrganizers = List.of();
    private Long searchedApplicant;
    private OrganizerName searchedName;

    void answer(List<SimilarClosedOrganizer> closedOrganizers) {
        similarClosedOrganizers = List.copyOf(closedOrganizers);
    }

    Long searchedApplicant() {
        return searchedApplicant;
    }

    OrganizerName searchedName() {
        return searchedName;
    }

    @Override
    public List<SimilarClosedOrganizer> similarClosedOrganizers(long applicantStaffAccountId, OrganizerName name) {
        searchedApplicant = applicantStaffAccountId;
        searchedName = name;
        return similarClosedOrganizers;
    }

    @Override
    public OrganizerApplicant applicant(long applicantStaffAccountId) {
        return APPLICANT;
    }

    @Override
    public ReopeningHistory reopeningHistory(long organizerId, long applicantStaffAccountId) {
        throw new UnsupportedOperationException("다시 열기 심사는 통합 테스트가 봅니다");
    }
}
