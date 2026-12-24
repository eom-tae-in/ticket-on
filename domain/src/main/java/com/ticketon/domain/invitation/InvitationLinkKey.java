package com.ticketon.domain.invitation;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 초대권 링크 주소의 열쇠 — 추측할 수 없다(docs/09 "링크 주소는 추측할 수 없어야 합니다"). 티켓의 QR 열쇠와 다른 값이다: 링크는 페이지 주소이고, 그
 * 안에 티켓마다 QR이 따로 있다.
 *
 * @param value URL 안전 문자 {@value #LENGTH}자 — 서비스가 {@link com.ticketon.common.TokenGenerator#urlSafe}로 뽑아 넘긴다
 */
public record InvitationLinkKey(String value) {

    public static final int LENGTH = 32;

    private static final Pattern FORMAT = Pattern.compile("[A-Za-z0-9_-]{" + LENGTH + "}");

    public InvitationLinkKey {
        Objects.requireNonNull(value, "value");
        if (!isValid(value)) {
            throw new IllegalArgumentException("초대권 링크 열쇠는 URL 안전 문자 " + LENGTH + "자입니다");
        }
    }

    /** 밖에서 받은 값이 열쇠가 될 수 있는지. */
    public static boolean isValid(String input) {
        return input != null && FORMAT.matcher(input).matches();
    }

    /** 로그에 열쇠가 남으면 링크가 새는 것과 같다. */
    @Override
    public String toString() {
        return "InvitationLinkKey[가림]";
    }
}
