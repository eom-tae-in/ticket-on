package com.ticketon.domain.event;

import com.ticketon.domain.policy.QuantityPolicy;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Objects;

/**
 * 주최자가 알린 회차의 출연자 변경 하나(docs/04 "출연자 변경"). 알리기 <b>전에</b> 산 표에만 권리가 생긴다 — 뒤에 산 사람은 알고 산 것이다. 한 회차에
 * 여러 번 알릴 수 있다.
 *
 * @param sessionId   출연자가 바뀐 회차
 * @param description 주최자가 적은 내용 — "밴드 파도 → 밴드 물결"
 * @param announcedAt 알린 시각
 */
public record PerformerChange(long sessionId, String description, Instant announcedAt) {

    public PerformerChange {
        if (sessionId < 1) {
            throw new IllegalArgumentException("회차 id는 1 이상이어야 합니다: " + sessionId);
        }
        Objects.requireNonNull(announcedAt, "announcedAt");
        description = normalize(description);
        if (!isAcceptableDescription(description)) {
            throw new IllegalArgumentException("출연자 변경 내용은 한 줄, 1~" + QuantityPolicy.PERFORMER_CHANGE_DESCRIPTION_MAXIMUM_LENGTH + "자여야 합니다");
        }
    }

    /** 그때 산 표가 이 변경을 모르고 산 것인지. */
    public boolean announcedAfter(Instant purchasedAt) {
        return announcedAt.isAfter(purchasedAt);
    }

    /** 적을 수 있는 내용인지 — 비어 있지 않은 한 줄이다. 입력 검증도 같은 규칙을 쓴다. */
    public static boolean isAcceptableDescription(String input) {
        String normalized = normalize(input);
        return !normalized.isEmpty() && normalized.lines().count() == 1
                && normalized.codePointCount(0, normalized.length()) <= QuantityPolicy.PERFORMER_CHANGE_DESCRIPTION_MAXIMUM_LENGTH;
    }

    private static String normalize(String input) {
        return Normalizer.normalize(input.strip(), Normalizer.Form.NFC);
    }
}
