package com.ticketon.domain.eventchange;

import com.ticketon.domain.policy.QuantityPolicy;
import java.text.Normalizer;
import java.util.Objects;

/**
 * 연기 · 장소 변경의 사유 — "주연 배우의 부상으로 한 주 미룹니다." 관리자가 읽고 승인하며, 승인되면 예매자에게 그대로 전달된다.
 *
 * @param value 앞뒤 공백을 걷고 NFC로 맞춘 글. 1~{@value QuantityPolicy#CHANGE_REASON_MAXIMUM_LENGTH}자다
 */
public record ChangeReason(String value) {

    public ChangeReason {
        Objects.requireNonNull(value, "value");
        value = normalize(value);
        if (!isAcceptable(value)) {
            throw new IllegalArgumentException("변경 사유는 1~" + QuantityPolicy.CHANGE_REASON_MAXIMUM_LENGTH + "자여야 합니다");
        }
    }

    /** 사유로 받을 수 있는 글인지. */
    public static boolean isAcceptable(String input) {
        String normalized = normalize(input);
        return !normalized.isEmpty() && normalized.codePointCount(0, normalized.length()) <= QuantityPolicy.CHANGE_REASON_MAXIMUM_LENGTH;
    }

    private static String normalize(String input) {
        return Normalizer.normalize(input.strip(), Normalizer.Form.NFC);
    }
}
