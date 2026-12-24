package com.ticketon.application.checkin.port.out;

import com.ticketon.domain.checkin.CheckinAccount;
import com.ticketon.domain.checkin.CheckinLoginId;
import java.util.Optional;

/** 검표 계정 저장소. 만들기와 재발급은 행사 줄을 잠근 채 부른다. */
public interface CheckinAccountRepository {

    /** @return id가 붙은 계정 */
    CheckinAccount add(CheckinAccount account);

    /** 비밀번호 해시를 바꾼다. */
    void update(CheckinAccount account);

    boolean existsByLoginId(CheckinLoginId loginId);

    Optional<CheckinAccount> findByLoginId(CheckinLoginId loginId);

    Optional<CheckinAccount> findByEventId(long eventId);

    Optional<CheckinAccount> findById(long checkinAccountId);
}
