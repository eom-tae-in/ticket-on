package com.ticketon.api.security;

import com.ticketon.domain.account.AccountKind;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminGrade;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.logout.CompositeLogoutHandler;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;

/**
 * 로그인 세션 열고 닫기 — 계정 확인을 마친 주체를 지금 세션에 로그인시키고, 로그아웃하면 지금 세션을 끝낸다.
 * <p>
 * 각 계정의 로그인 컨트롤러가 로그인 유스케이스로 이메일·비밀번호 등을 확인한 뒤, 돌려받은 주체로 {@link #logIn}을 부른다.
 * 세션은 Spring Session JDBC가 DB에 저장하고, 주체 이름 "종류:id"로 묶인다({@link AccountAuthentication}).
 * <ul>
 *   <li>세션 고정 공격을 막으려고 로그인 전에 세션 id를 바꾼다.</li>
 *   <li>로그인 전에 받아 둔 CSRF 토큰을 버린다. 다음 요청에서 새 토큰을 받는다.</li>
 *   <li>한 세션에는 주체 하나만 로그인한다. 세션은 영역마다 따로라({@link LoginArea}) 관객과 운영진은 한 브라우저에 함께 로그인해 있고,
 *       같은 영역에서 다른 계정으로 로그인하면 이전 주체를 대신한다.</li>
 *   <li>관리자는 {@link #logInAdmin}으로 등급을 함께 담는다 — 최고 관리자 전용 경로가 세션의 등급을 본다.</li>
 *   <li>세션의 비활성 만료와 쿠키 수명은 계정 종류가 정한다({@link AccountKind#loginIdleTimeout}, {@link AccountKind#keepsLoginAfterBrowserCloses}).</li>
 * </ul>
 * {@link #logOut}은 <b>지금 세션 하나만</b> 끝낸다. 같은 주체가 다른 기기에서 로그인한 세션은 그대로 둔다. 관리자 정지·탈퇴처럼
 * 그 주체의 세션을 모두 끊어야 할 때는 application의 SessionTerminationPort를 쓴다.
 */
public class SessionLogin {

    /** 비활성 만료가 없는 세션의 값 — Spring Session은 음수면 만료하지 않고 정리 작업도 지우지 않는다. */
    private static final int NO_IDLE_EXPIRY = -1;

    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder.getContextHolderStrategy();

    private final SecurityContextRepository securityContextRepository;

    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;

    private final LogoutHandler logoutHandler;

    public SessionLogin(SecurityContextRepository securityContextRepository, CsrfTokenRepository csrfTokenRepository) {
        this.securityContextRepository = securityContextRepository;
        this.sessionAuthenticationStrategy = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
        this.logoutHandler = new CompositeLogoutHandler(
                new CsrfLogoutHandler(csrfTokenRepository),
                securityContextLogoutHandler(securityContextRepository));
    }

    public void logIn(AccountRef account, HttpServletRequest request, HttpServletResponse response) {
        logIn(AccountAuthentication.of(account), account.kind(), request, response);
    }

    /** 관리자를 등급과 함께 로그인시킨다({@link AccountAuthentication#ofAdmin}). 그 밖은 {@link #logIn}과 같다. */
    public void logInAdmin(AccountRef admin, AdminGrade grade, HttpServletRequest request, HttpServletResponse response) {
        logIn(AccountAuthentication.ofAdmin(admin, grade), admin.kind(), request, response);
    }

    private void logIn(Authentication authentication, AccountKind kind, HttpServletRequest request, HttpServletResponse response) {
        sessionAuthenticationStrategy.onAuthentication(authentication, request, response);
        applyLoginLifetime(kind, request);

        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }

    private static void applyLoginLifetime(AccountKind kind, HttpServletRequest request) {
        int idleSeconds = kind.loginIdleTimeout().map(Duration::toSeconds).map(Math::toIntExact).orElse(NO_IDLE_EXPIRY);
        request.getSession().setMaxInactiveInterval(idleSeconds);
        if (kind.keepsLoginAfterBrowserCloses()) {
            // 쿠키는 세션 id가 바뀔 때만 쓰여 수명을 비활성 만료에 맞춰 늘려 가지 못한다. 쿠키는 오래 두고 만료는 서버의 세션이 맡는다
            request.setAttribute(SpringSessionRememberMeServices.REMEMBER_ME_LOGIN_ATTR, Boolean.TRUE);
        }
    }

    /**
     * 지금 세션을 끝낸다 — CSRF 토큰을 버리고, 세션을 없애고(DB의 세션 줄이 지워지고 세션 쿠키가 만료된다), 로그인 정보를 비운다.
     * 로그인하지 않았거나 세션이 없어도 오류 없이 끝난다.
     */
    public void logOut(HttpServletRequest request, HttpServletResponse response) {
        logoutHandler.logout(request, response, securityContextHolderStrategy.getContext().getAuthentication());
    }

    private static SecurityContextLogoutHandler securityContextLogoutHandler(
            SecurityContextRepository securityContextRepository) {
        SecurityContextLogoutHandler handler = new SecurityContextLogoutHandler();
        handler.setSecurityContextRepository(securityContextRepository);
        return handler;
    }
}
