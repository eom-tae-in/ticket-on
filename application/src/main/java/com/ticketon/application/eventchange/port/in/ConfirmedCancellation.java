package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.eventchange.CancellationCause;
import com.ticketon.domain.eventchange.ForceMajeureExplanation;
import java.util.Objects;
import java.util.Optional;

/**
 * 취소하며 고르고 적은 것.
 *
 * @param cause       주최자 사정 / 불가항력
 * @param explanation 불가항력의 까닭
 */
public record ConfirmedCancellation(CancellationCause cause, Optional<ForceMajeureExplanation> explanation) {

    public ConfirmedCancellation {
        Objects.requireNonNull(cause, "cause");
        Objects.requireNonNull(explanation, "explanation");
    }
}
