package com.ticketon.domain.checkin;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 검표 아이디 — "gate-482913". 서비스 전체에서 하나뿐이다. 비밀이 아니라 이름표라 짧고, 스태프가 태블릿에 옮겨 적기 쉽게 소문자와 숫자만 쓴다.
 *
 * @param value 소문자로 맞춘 값
 */
public record CheckinLoginId(String value) {

    /** 만들 때 뒤에 붙이는 숫자의 자릿수. */
    public static final int DIGIT_COUNT = 6;

    private static final String PREFIX = "gate-";

    private static final Pattern FORM = Pattern.compile(PREFIX + "[0-9]{" + DIGIT_COUNT + "}");

    public CheckinLoginId {
        Objects.requireNonNull(value, "value");
        if (!FORM.matcher(value).matches()) {
            throw new IllegalArgumentException("검표 아이디의 꼴이 아닙니다: " + value);
        }
    }

    /** @param digits 서비스가 만든 숫자 {@value #DIGIT_COUNT}자리 */
    public static CheckinLoginId issue(String digits) {
        return new CheckinLoginId(PREFIX + digits);
    }

    /** 저장소에 물어볼 수 있는 꼴인지 — 앞뒤 공백과 대소문자는 가리지 않는다. */
    public static boolean isValid(String input) {
        return input != null && FORM.matcher(normalize(input)).matches();
    }

    /** 로그인 화면에 적은 값. */
    public static CheckinLoginId of(String input) {
        return new CheckinLoginId(normalize(input));
    }

    private static String normalize(String input) {
        return input.strip().toLowerCase(Locale.ROOT);
    }
}
