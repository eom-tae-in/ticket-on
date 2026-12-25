package com.ticketon.domain.ticket;

import com.ticketon.domain.policy.QuantityPolicy;
import java.util.Objects;
import java.util.Optional;

/**
 * QR 재발행을 신청한 사유. 기타일 때만 직접 적은 글이 있다.
 *
 * @param kind 고른 사유
 * @param text 직접 적은 글, 앞뒤 공백을 걷는다. 기타가 아니면 null
 */
public record QrReissueReason(QrReissueReasonKind kind, String text) {

    public QrReissueReason {
        Objects.requireNonNull(kind, "kind");
        text = text == null ? null : text.strip();
        if ((kind == QrReissueReasonKind.OTHER) != (text != null && !text.isEmpty())) {
            throw new IllegalArgumentException("직접 적은 글은 기타일 때만, 비지 않게 있습니다: " + kind);
        }
        if (text != null && text.length() > QuantityPolicy.QR_REISSUE_REASON_MAXIMUM_LENGTH) {
            throw new IllegalArgumentException("재발행 사유는 " + QuantityPolicy.QR_REISSUE_REASON_MAXIMUM_LENGTH + "자까지입니다: " + text.length());
        }
    }

    public Optional<String> written() {
        return Optional.ofNullable(text);
    }

    /** 관리자가 읽는 한 줄 — "티켓이 외부에 유출됨", 기타면 직접 적은 글. */
    public String shown() {
        return written().orElse(kind.label());
    }
}
