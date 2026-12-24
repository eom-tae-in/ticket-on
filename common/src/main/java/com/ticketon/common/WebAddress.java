package com.ticketon.common;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

/**
 * 화면(웹)의 기준 주소 — 메일·문자에 넣을 링크와, 서버가 브라우저를 화면으로 되돌려 보낼 주소를 만든다.
 * <p>
 * 이메일 인증처럼 관객이 메일에서 눌러 여는 화면은 절대 주소가 필요하다. 카카오·구글 로그인을 마친 브라우저를 화면으로 돌려보낼 때도 같다.
 * 기준 주소는 배포마다 다르므로 실행 모듈이 설정에서 읽어 빈으로 만들고, 서비스가 주입받아 링크를 만든다. 추측 불가 값({@link TokenGenerator})처럼
 * 서비스가 만든 값을 도메인에 넘긴다.
 *
 * @param baseUri 기준 주소. http 또는 https의 절대 주소이고, 쿼리·조각(#)이 없으며 끝에 '/'가 없다.
 */
public record WebAddress(URI baseUri) {

    public WebAddress {
        Objects.requireNonNull(baseUri, "baseUri");
        String scheme = baseUri.getScheme();
        if (!"http".equals(scheme) && !"https".equals(scheme) || baseUri.getHost() == null) {
            throw new IllegalArgumentException("화면 기준 주소는 http(s) 절대 주소여야 합니다: " + baseUri);
        }
        if (baseUri.getRawQuery() != null || baseUri.getRawFragment() != null) {
            throw new IllegalArgumentException("화면 기준 주소에 쿼리나 조각(#)을 넣지 않습니다: " + baseUri);
        }
        String text = baseUri.toString();
        if (text.endsWith("/")) {
            baseUri = URI.create(text.substring(0, text.length() - 1));
        }
    }

    /**
     * 설정에 적은 주소로 만든다. 끝의 '/'는 떼어 낸다.
     *
     * @throws IllegalArgumentException http(s) 절대 주소가 아니거나 쿼리·조각이 있으면
     */
    public static WebAddress of(String baseUrl) {
        Objects.requireNonNull(baseUrl, "baseUrl");
        return new WebAddress(URI.create(baseUrl.strip()));
    }

    /**
     * 기준 주소 뒤에 경로를 붙인 화면 주소. 예: 기준 {@code https://ticket-on.example}, 경로 {@code /oauth/result}
     * → {@code https://ticket-on.example/oauth/result}
     *
     * @param path 화면 경로. '/'로 시작한다.
     */
    public String page(String path) {
        requirePath(path);
        return baseUri + path;
    }

    /**
     * 기준 주소 뒤에 경로와 쿼리 하나를 붙인 링크. 쿼리 값은 URL 인코딩한다.
     * 예: 기준 {@code https://ticket-on.example}, 경로 {@code /verify-email}, {@code token=abc}
     * → {@code https://ticket-on.example/verify-email?token=abc}
     *
     * @param path 화면 경로. '/'로 시작한다.
     */
    public String link(String path, String queryName, String queryValue) {
        Objects.requireNonNull(queryName, "queryName");
        Objects.requireNonNull(queryValue, "queryValue");
        return page(path) + "?" + encode(queryName) + "=" + encode(queryValue);
    }

    /**
     * 기준 주소 뒤에 경로와 쿼리 둘을 붙인 링크. 두 번째 쿼리 값이 없으면 첫 번째만 붙인다. 쿼리 값은 URL 인코딩한다.
     *
     * @param path 화면 경로. '/'로 시작한다.
     */
    public String link(String path, String queryName, String queryValue, String optionalQueryName,
            Optional<String> optionalQueryValue) {
        Objects.requireNonNull(optionalQueryName, "optionalQueryName");
        String link = link(path, queryName, queryValue);
        return optionalQueryValue.map(value -> link + "&" + encode(optionalQueryName) + "=" + encode(value)).orElse(link);
    }

    private static void requirePath(String path) {
        Objects.requireNonNull(path, "path");
        if (!path.startsWith("/")) {
            throw new IllegalArgumentException("화면 경로는 '/'로 시작해야 합니다: " + path);
        }
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
