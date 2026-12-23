package com.ticketon.domain.pricing;

/**
 * 회차 하나의 구역 하나 — 관객이 자리를 사는 단위. 같은 회차도 구역마다 매진이 따로라 살 수 있는지는 이 짝으로 본다({@link BundleProduct#startingPrice}).
 *
 * @param sessionId 회차 id
 * @param zoneId    구역 id
 */
public record SessionZone(long sessionId, long zoneId) {

    /**
     * @throws IllegalArgumentException id가 1보다 작으면
     */
    public SessionZone {
        if (sessionId < 1 || zoneId < 1) {
            throw new IllegalArgumentException("회차 · 구역 id는 1 이상이어야 합니다: 회차 " + sessionId + ", 구역 " + zoneId);
        }
    }
}
