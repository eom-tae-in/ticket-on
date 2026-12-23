package com.ticketon.api.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.session.web.http.CookieSerializer;

/**
 * 영역마다 이름이 다른 로그인 쿠키를 읽고 쓴다 — 어느 영역인지는 요청 주소가 정한다({@link LoginArea}).
 * <p>
 * 세션 표는 하나다. 쿠키 이름만 나뉘므로 관객으로 로그인해도 같은 브라우저의 주최자 로그인은 그대로 남는다.
 */
final class AreaCookieSerializer implements CookieSerializer {

    private final Map<LoginArea, CookieSerializer> serializers = new EnumMap<>(LoginArea.class);

    /** @param serializerOf 영역의 쿠키를 읽고 쓰는 것을 만드는 함수 */
    AreaCookieSerializer(Function<LoginArea, CookieSerializer> serializerOf) {
        for (LoginArea area : LoginArea.values()) {
            serializers.put(area, serializerOf.apply(area));
        }
    }

    @Override
    public void writeCookieValue(CookieValue cookieValue) {
        serializers.get(LoginArea.ofPath(pathOf(cookieValue.getRequest()))).writeCookieValue(cookieValue);
    }

    @Override
    public List<String> readCookieValues(HttpServletRequest request) {
        return LoginArea.readableFrom(pathOf(request)).stream()
                .flatMap(area -> serializers.get(area).readCookieValues(request).stream())
                .toList();
    }

    private static String pathOf(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
