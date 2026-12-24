package com.ticketon.application.organizer.service;

import com.ticketon.application.organizer.port.out.StaffBlockRepository;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/** 영구 정지로 차단된 사람을 막는다(docs/01 "정지 4단계"). 이메일로만 가려, 새 이메일을 쓰면 막지 못한다. */
final class StaffBlocks {

    private StaffBlocks() {
    }

    /** @throws RuleViolationException 그 이메일이 차단돼 있으면({@link OrganizerErrorCode#STAFF_BLOCKED}) */
    static void requireNotBlocked(StaffBlockRepository blockRepository, EmailAddress email) {
        if (blockRepository.isBlocked(email)) {
            throw new RuleViolationException(OrganizerErrorCode.STAFF_BLOCKED, "차단된 이메일의 운영진");
        }
    }
}
