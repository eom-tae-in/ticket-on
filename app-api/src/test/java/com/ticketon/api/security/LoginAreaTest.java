package com.ticketon.api.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("로그인 영역 — 주소가 어느 로그인 쿠키를 쓸지 정한다")
class LoginAreaTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "/api/auth/audience/login, AUDIENCE",
            "/api/auth/audience/oauth2/callback/kakao, AUDIENCE",
            "/api/audience/account, AUDIENCE",
            "/api/public/events, AUDIENCE",
            "/api/auth/staff/login, ORGANIZER",
            "/api/organizer/organizers/3/events, ORGANIZER",
            "/api/auth/admin/csrf-token, ADMIN",
            "/api/admin/super/admins, ADMIN",
            "/api/auth/checkin/login, CHECKIN",
            "/api/checkin/scans, CHECKIN",
            "/api/organizers, AUDIENCE"})
    @DisplayName("영역의 주소는 그 영역이고, 영역이 없는 주소는 관객이다")
    void areaOfPath(String path, LoginArea area) {
        assertThat(LoginArea.ofPath(path)).isEqualTo(area);
    }

    @Test
    @DisplayName("검표 화면은 운영진 로그인도 보지만, 검표 로그인 주소는 검표만 본다 — 운영진 로그인이 검표 로그인으로 바뀌지 않게")
    void checkinReadsStaffLoginOnlyForCheckinScreen() {
        assertThat(LoginArea.readableFrom("/api/checkin/scans")).containsExactly(LoginArea.CHECKIN, LoginArea.ORGANIZER);
        assertThat(LoginArea.readableFrom("/api/auth/checkin/login")).containsExactly(LoginArea.CHECKIN);
        assertThat(LoginArea.readableFrom("/api/organizer/events")).containsExactly(LoginArea.ORGANIZER);
    }
}
