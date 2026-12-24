package com.ticketon.api.security;

import com.ticketon.domain.policy.TimePolicy;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.PropertyMapper;
import org.springframework.boot.session.autoconfigure.SessionTimeout;
import org.springframework.boot.web.server.Cookie;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.session.Session;
import org.springframework.session.SessionRepository;
import org.springframework.session.jdbc.PostgreSqlJdbcIndexedSessionRepositoryCustomizer;
import org.springframework.session.security.web.authentication.SpringSessionRememberMeServices;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * 로그인 세션(Spring Session JDBC)의 비활성 만료 시간과 영역별 쿠키.
 * <p>
 * 값은 정책 숫자 모음에서 가져온다. 설정 파일에 숫자를 따로 적지 않는다(docs/rules/planning-docs.md "한곳에 모은다").
 * 이 빈이 있으면 Spring Boot는 spring.session.timeout·server.servlet.session.timeout 대신 이 값을 세션 저장소에 넣는다.
 * 여기 값은 로그인 전 세션의 것이고, 로그인하면 {@link SessionLogin}이 계정 종류의 값으로 바꾼다.
 */
@Configuration(proxyBeanMethods = false)
public class LoginSessionConfiguration {

    @Bean
    public SessionTimeout loginSessionTimeout() {
        return () -> TimePolicy.STAFF_AND_ADMIN_LOGIN_IDLE_TIMEOUT;
    }

    /**
     * 같은 세션의 요청 둘이 같은 이름의 값을 처음으로 함께 저장하면 나중 값을 남긴다(PostgreSQL의 ON CONFLICT).
     * 기본값은 중복 키 오류로 500이 된다 — 로그인 직후 탭 두 개가 CSRF 토큰을 받을 때 생긴다.
     */
    @Bean
    public PostgreSqlJdbcIndexedSessionRepositoryCustomizer concurrentAttributeWrites() {
        return new PostgreSqlJdbcIndexedSessionRepositoryCustomizer();
    }

    /**
     * 영역마다 이름이 다른 로그인 쿠키({@link LoginArea}). 속성(HttpOnly · SameSite · Secure)은 Spring Boot의 세션 쿠키 설정
     * (server.servlet.session.cookie)을 그대로 쓴다. 이 빈이 있으면 Spring Boot는 쿠키 하나짜리 기본값을 만들지 않는다.
     */
    @Bean
    public CookieSerializer loginCookieSerializer(ServerProperties serverProperties,
            ObjectProvider<SessionRepository<? extends Session>> sessionRepository) {
        Cookie settings = serverProperties.getServlet().getSession().getCookie();
        return new AreaCookieSerializer(area -> cookieSerializerOf(area, settings),
                sessionId -> isLoggedIn(sessionRepository.getObject().findById(sessionId)));
    }

    private static boolean isLoggedIn(Session session) {
        return session != null && session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY) != null;
    }

    private static CookieSerializer cookieSerializerOf(LoginArea area, Cookie settings) {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName(area.cookieName());
        serializer.setCookiePath("/");
        serializer.setRememberMeRequestAttribute(SpringSessionRememberMeServices.REMEMBER_ME_LOGIN_ATTR);
        PropertyMapper map = PropertyMapper.get();
        map.from(settings::getHttpOnly).to(serializer::setUseHttpOnlyCookie);
        map.from(settings::getSecure).to(serializer::setUseSecureCookie);
        map.from(settings::getSameSite).as(SameSite::attributeValue).to(serializer::setSameSite);
        return serializer;
    }
}
