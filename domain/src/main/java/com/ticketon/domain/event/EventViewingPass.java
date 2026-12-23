package com.ticketon.domain.event;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * 암호 보호 행사의 열람 허용 — 암호를 맞힌 관객이 로그인 세션에 갖는다(docs/03 "공개 수준 3단계").
 * <p>
 * 그때의 암호 해시를 한 번 더 해시한 값이다. 주최자가 암호를 바꾸면 해시가 달라져 옛 허용이 저절로 맞지 않게 되고, 세션에는 암호 해시가 남지 않는다.
 */
public record EventViewingPass(String value) {

    public EventViewingPass {
        Objects.requireNonNull(value, "value");
    }

    static EventViewingPass of(EventPasswordHash passwordHash) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(passwordHash.value().getBytes(StandardCharsets.UTF_8));
            return new EventViewingPass(HexFormat.of().formatHex(digest));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256이 없는 Java 실행 환경입니다", exception);
        }
    }

    @Override
    public String toString() {
        return "EventViewingPass[****]";
    }
}
