package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import java.util.Objects;

/**
 * 검표하는 기기 — 로그인 세션 하나. 같은 검표 계정으로 로그인한 태블릿 세 대가 저마다 다른 입구를 고른다(docs/01 "검표 계정"). 고른 값은 요청일 뿐이라
 * 검표할 때마다 다시 확인한다.
 *
 * @param account    검표 계정 또는 운영진
 * @param staffEvent 운영진이 고른 행사. 고르지 않았거나 검표 계정이면 null — 검표 계정의 행사는 계정이 정한다
 * @param entranceId 고른 입구. 고르지 않았으면 null
 */
public record CheckinDevice(AccountRef account, StaffEvent staffEvent, Long entranceId) {

    public CheckinDevice {
        Objects.requireNonNull(account, "account");
        if (account.kind() != AccountKind.CHECKIN && account.kind() != AccountKind.STAFF) {
            throw new IllegalArgumentException("검표는 검표 계정과 운영진만 합니다: " + account.principalName());
        }
    }

    public boolean isStaff() {
        return account.kind() == AccountKind.STAFF;
    }

    /** 운영진이 고른 행사와 그 주최자. */
    public record StaffEvent(long organizerId, long eventId) {
    }
}
