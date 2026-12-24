package com.ticketon.application.organizer.port.out;

import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.organizer.StaffBlock;
import java.util.List;
import java.util.Optional;

/** 차단한 사람 저장소 — 나가는 포트. */
public interface StaffBlockRepository {

    void add(StaffBlock newBlock);

    /** 그 이메일이 지금 차단돼 있는지. 대소문자는 가리지 않는다. */
    boolean isBlocked(EmailAddress email);

    /** 풀지 않은 차단 하나를 잠그고 읽는다. */
    Optional<StaffBlock> findActiveByIdForUpdate(long id);

    /** 풀지 않은 차단 — 최근 것부터. */
    List<StaffBlock> findActive();

    void saveLift(StaffBlock lifted);
}
