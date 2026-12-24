package com.ticketon.api.security;

import com.ticketon.domain.account.AccountKind;
import java.util.Arrays;
import java.util.List;

/**
 * 로그인 영역 — 관객 · 주최 · 관리자 · 검표. 영역마다 로그인 쿠키를 따로 둔다(docs/01 "같은 이메일로 양쪽 가입", docs/16 "서버와 연결").
 * <p>
 * 한 브라우저에서 관객과 주최자로 함께 로그인해 둘 수 있고, 로그아웃은 그 영역만 끊는다. 요청이 어느 영역의 것인지는 주소가 정한다 —
 * {@code /api/auth/<영역>}과 {@code /api/<영역>}. 로그인 없이 여는 공개 경로({@code /api/public})처럼 영역이 없는 주소는 관객 영역이다.
 * 공개 화면은 관객이 보고, 로그인했으면 그 관객으로 답한다.
 */
public enum LoginArea {

    AUDIENCE(AccountKind.AUDIENCE, "TICKETON_AUDIENCE", "/api/auth/audience", "/api/audience"),

    ORGANIZER(AccountKind.STAFF, "TICKETON_ORGANIZER", "/api/auth/staff", "/api/organizer"),

    ADMIN(AccountKind.ADMIN, "TICKETON_ADMIN", "/api/auth/admin", "/api/admin"),

    CHECKIN(AccountKind.CHECKIN, "TICKETON_CHECKIN", "/api/auth/checkin", "/api/checkin");

    private static final String CSRF_TOKEN_PATH = "/csrf-token";

    private final AccountKind accountKind;
    private final String cookieName;
    private final String authPath;
    private final String apiPath;

    LoginArea(AccountKind accountKind, String cookieName, String authPath, String apiPath) {
        this.accountKind = accountKind;
        this.cookieName = cookieName;
        this.authPath = authPath;
        this.apiPath = apiPath;
    }

    /** 그 주소가 속한 영역. 어느 영역의 주소도 아니면 관객 영역이다. */
    public static LoginArea ofPath(String path) {
        return Arrays.stream(values())
                .filter(area -> isUnder(path, area.authPath) || isUnder(path, area.apiPath))
                .findFirst()
                .orElse(AUDIENCE);
    }

    /**
     * 그 주소에서 로그인을 찾을 영역 — 앞의 것부터 본다. 검표 화면은 운영진도 여므로(docs/13) 검표 로그인이 없으면 주최 영역의 로그인을 쓴다.
     * 검표 로그인({@code /api/auth/checkin})에서는 검표 영역만 본다 — 운영진의 로그인을 검표 로그인으로 바꾸지 않는다.
     */
    static List<LoginArea> readableFrom(String path) {
        return isUnder(path, CHECKIN.apiPath) ? List.of(CHECKIN, ORGANIZER) : List.of(ofPath(path));
    }

    /** 이 영역에 로그인하는 계정 종류. */
    public AccountKind accountKind() {
        return accountKind;
    }

    /** 이 영역의 로그인 쿠키 이름. */
    public String cookieName() {
        return cookieName;
    }

    /** 이 영역의 CSRF 토큰을 받는 주소. */
    public String csrfTokenPath() {
        return authPath + CSRF_TOKEN_PATH;
    }

    /**
     * 그 주소의 요청에 실을 CSRF 토큰을 받는 주소. 검표 화면({@code /api/checkin})은 검표 로그인과 운영진 로그인을 함께 받으므로, 토큰도 같은 로그인을
     * 찾는 주소에서 받는다.
     */
    public static String csrfTokenPathOf(String path) {
        return isUnder(path, CHECKIN.apiPath) ? CHECKIN.apiPath + CSRF_TOKEN_PATH : ofPath(path).csrfTokenPath();
    }

    private static boolean isUnder(String path, String prefix) {
        return path.equals(prefix) || path.startsWith(prefix + "/");
    }
}
