package com.ticketon.domain.invitation;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 초대권 번호 — 추측할 수 없는 숫자. 티켓 번호의 앞부분이 된다("0091-1"). 예매번호와 같은 꼴이라 현장에서 같은 방법으로 찾는다.
 *
 * @param value 숫자 {@value #LENGTH}자리 — 서비스가 {@link com.ticketon.common.TokenGenerator#digits}로 뽑아 넘긴다
 */
public record InvitationNumber(String value) {

    public static final int LENGTH = 12;

    private static final Pattern FORMAT = Pattern.compile("[0-9]{" + LENGTH + "}");

    public InvitationNumber {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("초대권 번호는 숫자 " + LENGTH + "자리입니다");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
