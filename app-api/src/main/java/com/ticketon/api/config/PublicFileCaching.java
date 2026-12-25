package com.ticketon.api.config;

import java.time.Duration;
import org.springframework.http.CacheControl;

/**
 * 공개 그림 파일(로고 · 포스터)을 브라우저가 간직하는 시간. 파일마다 열쇠가 달라 바꾼 그림은 새 주소로 열리므로 같은 주소의 내용은 달라지지 않는다. 그래도 하루만
 * 둔다 — 관리자가 초기화한 로고가 오래 남지 않게 한다.
 */
public final class PublicFileCaching {

    public static final CacheControl ONE_DAY = CacheControl.maxAge(Duration.ofDays(1)).cachePublic();

    private PublicFileCaching() {
    }
}
