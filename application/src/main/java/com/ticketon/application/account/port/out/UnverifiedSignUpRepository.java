package com.ticketon.application.account.port.out;

import java.time.Instant;

/**
 * 이메일 인증을 마치지 않은 가입의 저장소 — 나가는 포트. 제때 인증하지 않은 가입을 지운다(docs/01 "인증 메일을 못 받았을 때").
 * <p>
 * 지우는 것은 인증 대기 계정과 그 계정에 딸린 것(인증 링크, 동의 기록, 카카오·구글 연결)이다. 인증 대기 계정은 로그인한 적이 없어 그 밖에
 * 남긴 것이 없다. 링크를 하나라도 아직 열 수 있으면(인증 메일을 다시 받은 계정) 지우지 않는다.
 */
public interface UnverifiedSignUpRepository {

    /**
     * 모든 인증 링크의 유효 시간이 지난 인증 대기 관객 가입을 지운다.
     *
     * @return 지운 가입 수
     */
    int deleteExpiredAudienceSignUps(Instant now);

    /**
     * 모든 인증 링크의 유효 시간이 지난 인증 대기 운영진 가입을 지운다.
     *
     * @return 지운 가입 수
     */
    int deleteExpiredStaffSignUps(Instant now);
}
