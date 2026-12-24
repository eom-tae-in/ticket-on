package com.ticketon.domain.invitation;

import java.util.Objects;

/**
 * 받는 사람 / 용도 — 사람 이름이 아니어도 된다(docs/09). "김기자", "○○기업", "기자석", "음향 콘솔". 목록에서 이것으로 찾는다.
 *
 * @param value 1~{@value #MAX_LENGTH}자, 앞뒤 공백 없음
 */
public record InvitationRecipient(String value) {

    public static final int MAX_LENGTH = 50;

    public InvitationRecipient {
        Objects.requireNonNull(value, "value");
        if (!isValid(value) || !value.equals(value.strip())) {
            throw new IllegalArgumentException("받는 사람 / 용도는 1~" + MAX_LENGTH + "자입니다");
        }
    }

    /** 앞뒤 공백을 걷어 만든다. */
    public static InvitationRecipient of(String input) {
        return new InvitationRecipient(Objects.requireNonNull(input, "input").strip());
    }

    public static boolean isValid(String input) {
        return input != null && !input.isBlank() && input.strip().length() <= MAX_LENGTH;
    }

    @Override
    public String toString() {
        return value;
    }
}
