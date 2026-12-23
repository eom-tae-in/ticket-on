package com.ticketon.domain.event;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 미리보기 링크의 열쇠 — 운영진이 판매를 시작하기 전에 관객 화면을 확인하는 링크에 들어가는 추측할 수 없는 값(docs/03 "미리보기 링크로 관객 화면을
 * 확인할 수 있습니다. 그 링크로는 예매가 되지 않습니다").
 * <p>
 * 공개 주소({@link EventPublicAddress})와 따로 둔다 — 공개 주소는 이미 뿌린 관객 링크라, 작성 중 행사가 그 주소로 열리면 안 된다. 이 값을 아는 것이
 * 곧 작성 중 행사를 볼 자격이라 문자열로 바꾸면 가린다.
 *
 * @param value URL 안전 문자(RFC 4648 base64url 알파벳) {@value #LENGTH}자 — 192비트
 */
public record EventPreviewToken(String value) {

    /** 값의 길이(URL 안전 문자 수). */
    public static final int LENGTH = 32;

    private static final Pattern FORM = Pattern.compile("[A-Za-z0-9_-]{" + LENGTH + "}");

    public EventPreviewToken {
        Objects.requireNonNull(value, "value");
        if (!FORM.matcher(value).matches()) {
            throw new IllegalArgumentException("미리보기 열쇠의 꼴이 아닙니다");
        }
    }

    /** 미리보기 열쇠의 꼴인지. 링크로 들어온 값을 저장소에 묻기 전에 거르려고 둔다. */
    public static boolean isValid(String input) {
        return input != null && FORM.matcher(input).matches();
    }

    @Override
    public String toString() {
        return "EventPreviewToken[****]";
    }
}
