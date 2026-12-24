package com.ticketon.application.admin.port.out;

import com.ticketon.application.admin.query.FoundStaff;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.Nickname;
import java.util.Optional;

/** 관리자 운영진 찾기 — 읽기 전용 나가는 포트. */
public interface StaffDirectoryQueryPort {

    /** 탈퇴한 사람도 닉네임으로 찾는다. */
    Optional<FoundStaff> findByNickname(Nickname nickname);

    Optional<FoundStaff> findByEmail(EmailAddress email);
}
