package com.ticketon.api.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import org.springframework.session.web.http.CookieSerializer;

/**
 * 영역마다 이름이 다른 로그인 쿠키를 읽고 쓴다 — 어느 영역인지는 요청 주소가 정한다({@link LoginArea}).
 * <p>
 * 세션 표는 하나다. 쿠키 이름만 나뉘므로 관객으로 로그인해도 같은 브라우저의 주최자 로그인은 그대로 남는다.
 */
final class AreaCookieSerializer implements CookieSerializer {

    private final Map<LoginArea, CookieSerializer> serializers = new EnumMap<>(LoginArea.class);
    private final Predicate<String> loggedIn;

    /**
     * @param serializerOf 영역의 쿠키를 읽고 쓰는 것을 만드는 함수
     * @param loggedIn     그 id의 세션에 로그인해 있는지
     */
    AreaCookieSerializer(Function<LoginArea, CookieSerializer> serializerOf, Predicate<String> loggedIn) {
        this.loggedIn = loggedIn;
        for (LoginArea area : LoginArea.values()) {
            serializers.put(area, serializerOf.apply(area));
        }
    }

    @Override
    public void writeCookieValue(CookieValue cookieValue) {
        serializers.get(LoginArea.ofPath(pathOf(cookieValue.getRequest()))).writeCookieValue(cookieValue);
    }

    /**
     * 읽을 영역이 둘이면 로그인해 있는 세션을 앞에 둔다. 검표 로그인 화면을 열었다 닫거나 로그아웃한 브라우저에는 로그인하지 않은 검표 세션이 남는데, 그것이
     * 운영진의 로그인을 가리면 안 된다.
     */
    @Override
    public List<String> readCookieValues(HttpServletRequest request) {
        List<String> sessionIds = LoginArea.readableFrom(pathOf(request)).stream()
                .flatMap(area -> serializers.get(area).readCookieValues(request).stream())
                .toList();
        if (sessionIds.size() < 2) {
            return sessionIds;
        }
        return sessionIds.stream().sorted(Comparator.comparing(sessionId -> !loggedIn.test(sessionId))).toList();
    }

    private static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
