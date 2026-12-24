package com.ticketon.application.account.port.out;

import com.ticketon.domain.account.AudiencePersonalInformation;

/** 관객이 서비스를 쓰며 남긴 기록 가운데 탈퇴하면 바로 지우는 것(docs/11 "회원 탈퇴 시"). */
public interface AudienceServiceRecordRepository {

    /**
     * 알림함 · 수신 설정 · 알림 발송 이력, 이메일 인증 링크, 카카오 · 구글 연결, 오픈 알림 신청, 전날 안내 기록을 지운다.
     *
     * @param destroyed 파기하기 전의 개인정보 — 발송 이력은 주소로 남아 있어 이것으로 찾는다
     */
    void deleteAllOf(long audienceAccountId, AudiencePersonalInformation destroyed);
}
