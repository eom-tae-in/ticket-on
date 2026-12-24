package com.ticketon.domain.organizer;

import static com.ticketon.domain.organizer.OrganizerFixtures.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** docs/01 "정지 4단계". */
@DisplayName("주최자 정지")
class OrganizerSuspensionTest {

    private static final long ORGANIZER = 3L;
    private static final Instant NOW = Instant.parse("2026-12-24T09:00:00Z");
    private static final Instant LATER = NOW.plus(Duration.ofDays(1));

    @Test
    @DisplayName("단계를 올리면 앞의 정지가 끝나고 새 정지가 걸린다")
    void raisingEndsPrevious() {
        OrganizerSuspension first = suspend(SuspensionStage.NEW_EVENTS_BLOCKED, Optional.empty(), NOW);

        OrganizerSuspension second = suspend(SuspensionStage.FULL_REFUND, Optional.of(first), LATER);

        assertThat(first.endedAt()).contains(LATER);
        assertThat(second.stage()).isEqualTo(SuspensionStage.FULL_REFUND);
        assertThat(second.endedAt()).isEmpty();
    }

    @Test
    @DisplayName("같은 단계는 다시 걸 수 있고, 낮은 단계로는 바꿀 수 없다")
    void stageDoesNotGoDown() {
        OrganizerSuspension current = suspend(SuspensionStage.SALES_STOPPED, Optional.empty(), NOW);

        assertRejected(() -> suspend(SuspensionStage.NEW_EVENTS_BLOCKED, Optional.of(current), LATER),
                OrganizerErrorCode.SUSPENSION_STAGE_LOWER);
        assertThat(current.endedAt()).isEmpty();
        assertThat(suspend(SuspensionStage.SALES_STOPPED, Optional.of(current), LATER).stage()).isEqualTo(SuspensionStage.SALES_STOPPED);
    }

    @ParameterizedTest
    @EnumSource(value = SuspensionStage.class, names = "PERMANENT", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("1~3단계는 해제할 수 있다")
    void liftable(SuspensionStage stage) {
        OrganizerSuspension suspension = suspend(stage, Optional.empty(), NOW);

        suspension.lift(LATER);

        assertThat(suspension.endedAt()).contains(LATER);
    }

    @Test
    @DisplayName("영구 정지는 해제할 수 없다")
    void permanentIsFinal() {
        OrganizerSuspension permanent = suspend(SuspensionStage.PERMANENT, Optional.empty(), NOW);

        assertRejected(() -> permanent.lift(LATER), OrganizerErrorCode.PERMANENT_SUSPENSION_NOT_LIFTABLE);
    }

    @Test
    @DisplayName("사유는 비울 수 없다")
    void reasonIsRequired() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> OrganizerSuspension.suspend(ORGANIZER, SuspensionStage.SALES_STOPPED, "  ", Optional.empty(), NOW));
    }

    private static OrganizerSuspension suspend(SuspensionStage stage, Optional<OrganizerSuspension> current, Instant now) {
        return OrganizerSuspension.suspend(ORGANIZER, stage, "신고를 확인하고 있습니다.", current, now);
    }
}
