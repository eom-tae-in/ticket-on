package com.ticketon.application.account.port.in;

/**
 * 제때 인증하지 않은 가입을 지운 결과.
 *
 * @param audienceCount 지운 관객 가입 수
 * @param staffCount    지운 운영진 가입 수
 */
public record PurgeUnverifiedSignUpsResult(int audienceCount, int staffCount) {
}
