package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.BlockedOrganizer;
import com.ticketon.application.admin.query.BlockedPhoneNumber;
import com.ticketon.domain.organizer.StaffBlock;
import java.util.List;

/** 차단 목록 — 종류마다 최근 것부터. */
public record BlockListResult(List<BlockedOrganizer> organizers, List<Staff> staff, List<BlockedPhoneNumber> phoneNumbers) {

    /** @param organizerName 영구 정지한 주최자명 */
    public record Staff(StaffBlock block, String organizerName) {
    }
}
