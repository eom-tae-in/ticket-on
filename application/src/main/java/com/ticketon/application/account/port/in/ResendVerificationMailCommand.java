package com.ticketon.application.account.port.in;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.EmailAddress;
import java.util.Objects;
import java.util.Optional;

/**
 * 인증 메일 다시 보내기 입력.
 *
 * @param accountKind 가입한 쪽 — 관객({@link AccountKind#AUDIENCE}) 또는 주최자({@link AccountKind#STAFF}). 이메일을 인증하는 가입은 이 둘뿐이다.
 * @param email       가입할 때 적은 이메일. 대소문자는 가리지 않는다.
 * @param returnPath  로그인한 뒤 돌아갈 화면 경로. 같은 사이트 안의 경로이고, 메일의 링크에 실린다
 */
public record ResendVerificationMailCommand(AccountKind accountKind, EmailAddress email,
        Optional<String> returnPath) {

    /**
     * @throws IllegalArgumentException 관객·주최자가 아닌 종류(관리자·검표)면
     */
    public ResendVerificationMailCommand {
        Objects.requireNonNull(accountKind, "accountKind");
        Objects.requireNonNull(email, "email");
        Objects.requireNonNull(returnPath, "returnPath");
        if (accountKind != AccountKind.AUDIENCE && accountKind != AccountKind.STAFF) {
            throw new IllegalArgumentException("이메일 인증을 하지 않는 계정 종류입니다: " + accountKind);
        }
    }
}
