package com.ticketon.application.account.port.in;

/**
 * 제때 인증하지 않은 가입 지우기 — 들어오는 포트. 마지막 인증 링크의 유효 시간이 지난 인증 대기 가입(관객, 운영진)을 지운다. 지우지 않으면 번호와
 * 이메일, 닉네임을 쥐고 있어 본인도 다시 가입할 수 없다(docs/01 "인증 메일을 못 받았을 때").
 */
public interface PurgeUnverifiedSignUpsUseCase {

    PurgeUnverifiedSignUpsResult purgeUnverifiedSignUps();
}
