package com.ticketon.domain.account;

import java.util.Objects;

/**
 * 로그인 시도를 세는 단위 — 같은 계정에 같은 접속 주소(docs/01 "로그인 시도 제한").
 * <p>
 * 계정만 보면 남이 일부러 틀려 본인의 로그인을 막을 수 있고, 주소만 보면 공연장 와이파이를 함께 쓰는 사람들이 막힌다. 계정은 id가 아니라 적은
 * 로그인 아이디로 가른다 — 이메일, 검표 계정은 검표 아이디. 가입한 적 없는 이메일도 똑같이 세고 막아, 막히는지를 보고 가입 여부를 알아낼 수 없다.
 *
 * @param accountKind   로그인하려는 계정 종류
 * @param loginId       적은 로그인 아이디. 대소문자는 가리지 않는다(저장소)
 * @param clientAddress 접속 주소
 */
public record LoginAttemptKey(AccountKind accountKind, String loginId, ClientAddress clientAddress) {

    public LoginAttemptKey {
        Objects.requireNonNull(accountKind, "accountKind");
        Objects.requireNonNull(loginId, "loginId");
        Objects.requireNonNull(clientAddress, "clientAddress");
    }

    /** 이메일로 로그인하는 계정. */
    public LoginAttemptKey(AccountKind accountKind, EmailAddress email, ClientAddress clientAddress) {
        this(accountKind, email.value(), clientAddress);
    }

    /**
     * 암호 보호 행사의 암호. 로그인은 아니지만 추측을 막는 규칙이 같다(docs/06 "공개 수준"). 이메일에는 '@'가 꼭 있어 관객 계정과 섞이지 않는다.
     */
    public static LoginAttemptKey ofEventPassword(String eventPublicAddress, ClientAddress clientAddress) {
        return new LoginAttemptKey(AccountKind.AUDIENCE, "event:" + eventPublicAddress, clientAddress);
    }
}
