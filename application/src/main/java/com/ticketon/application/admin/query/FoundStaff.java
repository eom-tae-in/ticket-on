package com.ticketon.application.admin.query;

import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.StaffRole;
import java.time.Instant;
import java.util.List;

/**
 * 관리자가 찾은 운영진.
 *
 * @param email        탈퇴했으면 null
 * @param introduction 한 줄 소개. 없으면 null
 * @param affiliations 지금 소속이 먼저, 그 다음 지난 소속
 */
public record FoundStaff(long staffAccountId, String nickname, String email, String introduction, List<Affiliation> affiliations) {

    /** 소속 한 줄. 지금 소속이면 endedAt이 null이다. */
    public record Affiliation(long organizerId, String organizerName, OrganizerStatus organizerStatus, StaffRole role, Instant startedAt,
            Instant endedAt) {
    }
}
