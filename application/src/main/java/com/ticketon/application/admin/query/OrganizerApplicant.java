package com.ticketon.application.admin.query;

import java.time.Instant;
import java.util.Objects;

/**
 * 주최자를 신청한 사람 — 심사 화면에 누구의 로그인인지 보인다(Figma "주최자 심사"). 본명은 담지 않는다.
 *
 * @param nickname   운영진 닉네임
 * @param signedUpAt 주최자 쪽 로그인을 만든 일시
 */
public record OrganizerApplicant(String nickname, Instant signedUpAt) {

    public OrganizerApplicant {
        Objects.requireNonNull(nickname, "nickname");
        Objects.requireNonNull(signedUpAt, "signedUpAt");
    }
}
