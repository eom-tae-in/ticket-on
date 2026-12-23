package com.ticketon.application.account.port.in;

import com.ticketon.domain.error.RuleViolationException;

/**
 * 관리자 로그인 — 들어오는 포트(docs/01 "계정 4종", "관리자 2등급", docs/16 "로그인").
 * <p>
 * 이메일·비밀번호가 맞는 관리자 계정이면 로그인할 주체({@code ADMIN:id})와 등급을 돌려준다. 같은 이메일의 관객 계정·운영진 로그인은 보지
 * 않는다 — 그 비밀번호로는 관리자로 로그인할 수 없다.
 * <p>
 * 세션을 여는 일은 들어오는 어댑터가 한다. 이 유스케이스는 계정을 확인하고, 이어서 틀린 횟수만 남긴다(docs/01 "로그인 시도 제한").
 */
public interface LogInAdminUseCase {

    /**
     * @throws RuleViolationException 그 이메일의 관리자 계정이 없거나 비밀번호가 틀리면 — 까닭과 상관없이 같은 코드·문구
     *                                (ADMIN_LOGIN_FAILED)다. 계정이 있는지 드러나지 않게.
     *                                같은 계정에 같은 접속 주소로 이어서 여러 번 틀려 막혀 있으면 LOGIN_TEMPORARILY_BLOCKED다.
     */
    LogInAdminResult logIn(LogInAdminCommand command);
}
