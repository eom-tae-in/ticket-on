package com.ticketon.domain.eventchange;

import com.ticketon.domain.policy.QuantityPolicy;
import java.text.Normalizer;
import java.util.Objects;
import java.util.Optional;

/**
 * 불가항력이라고 적은 까닭 — "태풍 경보로 서울시가 야외 행사 중지를 요청했습니다." 관리자가 이 글을 읽고 배상을 정한다(docs/04 "불가항력이면 배상이
 * 없습니다"). 관객에게는 보이지 않는다.
 *
 * @param value 앞뒤 공백을 걷고 NFC로 맞춘 글. 비어 있지 않고 {@value QuantityPolicy#FORCE_MAJEURE_EXPLANATION_MAXIMUM_LENGTH}자 이하다
 */
public record ForceMajeureExplanation(String value) {

    public ForceMajeureExplanation {
        Objects.requireNonNull(value, "value");
        value = normalize(value);
        if (value.isEmpty() || isTooLong(value)) {
            throw new IllegalArgumentException("불가항력의 까닭은 1~" + QuantityPolicy.FORCE_MAJEURE_EXPLANATION_MAXIMUM_LENGTH + "자여야 합니다");
        }
    }

    /** @return 적지 않았거나 공백뿐이면 비어 있다 */
    public static Optional<ForceMajeureExplanation> fromInput(String input) {
        return input == null || input.isBlank() ? Optional.empty() : Optional.of(new ForceMajeureExplanation(input));
    }

    /** {@link #fromInput}으로 받을 수 있는 값인지. */
    public static boolean isAcceptable(String input) {
        return input == null || !isTooLong(normalize(input));
    }

    private static String normalize(String input) {
        return Normalizer.normalize(input.strip(), Normalizer.Form.NFC);
    }

    private static boolean isTooLong(String normalized) {
        return normalized.codePointCount(0, normalized.length()) > QuantityPolicy.FORCE_MAJEURE_EXPLANATION_MAXIMUM_LENGTH;
    }
}
