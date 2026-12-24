package com.ticketon.domain.account;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 수신 거부 링크의 열쇠. 로그인 없이 그 사람의 마케팅 수신을 끊을 수 있는 값이라 추측할 수 없어야 하고, 문자열로 바꾸면 가린다
 * (docs/12 "마케팅 발송").
 *
 * @param value URL 안전 문자 {@value #LENGTH}자
 */
public record MarketingUnsubscribeKey(String value) {

    public static final int LENGTH = 32;

    private static final Pattern FORM = Pattern.compile("[A-Za-z0-9_-]{" + LENGTH + "}");

    public MarketingUnsubscribeKey {
        if (!isValid(Objects.requireNonNull(value, "value"))) {
            throw new IllegalArgumentException("수신 거부 열쇠의 꼴이 아닙니다");
        }
    }

    /** 링크로 들어온 값을 저장소에 묻기 전에 거른다. */
    public static boolean isValid(String input) {
        return input != null && FORM.matcher(input).matches();
    }

    @Override
    public String toString() {
        return "MarketingUnsubscribeKey[****]";
    }
}
