package com.ticketon.application.organizer.service;

import com.ticketon.application.organizer.port.out.StaffBlockRepository;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.organizer.StaffBlock;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** 메모리 차단 저장소 — 운영진 유스케이스가 쓰는 차단 확인만 한다. 차단을 걸고 푸는 일은 관리자 유스케이스의 테스트가 본다. */
final class FakeStaffBlockRepository implements StaffBlockRepository {

    private final Set<EmailAddress> blocked = new HashSet<>();

    /** 그 이메일을 차단해 둔다. */
    void block(String email) {
        blocked.add(EmailAddress.of(email));
    }

    @Override
    public boolean isBlocked(EmailAddress email) {
        return blocked.contains(email);
    }

    @Override
    public void add(StaffBlock newBlock) {
        throw new UnsupportedOperationException("차단은 관리자 유스케이스가 저장합니다");
    }

    @Override
    public Optional<StaffBlock> findActiveByIdForUpdate(long id) {
        throw new UnsupportedOperationException("차단은 관리자 유스케이스가 풉니다");
    }

    @Override
    public List<StaffBlock> findActive() {
        throw new UnsupportedOperationException("차단 목록은 관리자 유스케이스가 봅니다");
    }

    @Override
    public void saveLift(StaffBlock lifted) {
        throw new UnsupportedOperationException("차단은 관리자 유스케이스가 풉니다");
    }
}
