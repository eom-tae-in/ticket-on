package com.ticketon.domain.organizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.domain.error.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("주최자 닫기와 다시 열기 (docs/01 \"탈퇴와 주최자 닫기\", \"닫힌 주최자를 다시 열 때\")")
class OrganizerClosingTest {

    private static final long TROUPE = 8;
    private static final long JUNGHOON = 1;
    private static final long OPERATOR = 2;
    private static final Instant NOW = Instant.parse("2026-12-24T03:00:00Z");

    private static Organizer troupe(OrganizerStatus status) {
        return Organizer.restore(TROUPE, OrganizerName.of("소극단 모퉁이"), status, OrganizerPublicProfile.empty());
    }

    private static void assertRejected(OrganizerErrorCode code, ThrowingCallable call) {
        assertThatExceptionOfType(DomainException.class).isThrownBy(call)
                .satisfies(rejected -> assertThat(rejected.errorCode()).isEqualTo(code));
    }

    @Test
    @DisplayName("정산이 끝나지 않은 행사나 미수금이 있으면 닫지 못하고, 둘 다 없으면 닫힌다")
    void closesOnlyWhenEverythingIsSettled() {
        Organizer organizer = troupe(OrganizerStatus.ACTIVE);

        assertRejected(OrganizerErrorCode.ORGANIZER_HAS_UNSETTLED_EVENT, () -> organizer.close(true, false));
        assertRejected(OrganizerErrorCode.ORGANIZER_HAS_RECEIVABLE, () -> organizer.close(false, true));
        assertThat(organizer.status()).isEqualTo(OrganizerStatus.ACTIVE);

        organizer.close(false, false);
        assertThat(organizer.status()).isEqualTo(OrganizerStatus.CLOSED);
        assertRejected(OrganizerErrorCode.ORGANIZER_NOT_ACTIVE, () -> organizer.close(false, false));
    }

    @Test
    @DisplayName("소유자가 닫으면 전원의 소속이 같은 때에 끝나고 역할은 이력에 남는다. 운영자는 닫지 못한다")
    void endsEveryMembership() {
        OrganizerStaff staff = OrganizerStaff.startWithOwner(TROUPE, JUNGHOON, NOW.minus(Duration.ofDays(30)));
        staff.addOperator(OPERATOR, NOW.minus(Duration.ofDays(10)));

        assertRejected(OrganizerErrorCode.OWNER_ONLY_ACTION, () -> staff.endAllByClosing(OPERATOR, NOW));
        List<StaffMembership> ended = staff.endAllByClosing(JUNGHOON, NOW);

        assertThat(ended).extracting(StaffMembership::role).containsExactlyInAnyOrder(StaffRole.OWNER, StaffRole.OPERATOR);
        assertThat(ended).allSatisfy(membership -> assertThat(membership.endedAt()).isEqualTo(NOW));
        assertThat(staff.activeMemberships()).isEmpty();
    }

    @Test
    @DisplayName("닫힌 주최자만 다시 열기를 신청한다")
    void reopeningNeedsClosedOrganizer() {
        OrganizerApplicationForm form = OrganizerFixtures.twelveMonthsForm();

        assertRejected(OrganizerErrorCode.ORGANIZER_NOT_CLOSED,
                () -> OrganizerApplication.submitReopening(troupe(OrganizerStatus.PERMANENTLY_SUSPENDED), JUNGHOON, form, NOW));
        OrganizerApplication reopening = OrganizerApplication.submitReopening(troupe(OrganizerStatus.CLOSED), JUNGHOON, form, NOW);
        assertThat(reopening.kind()).isEqualTo(OrganizerApplicationKind.REOPENING);
        assertThat(reopening.organizerId()).isEqualTo(TROUPE);
    }

    @Test
    @DisplayName("새 신청을 다시 열기로 돌리면 그 닫힌 주최자를 가리킨다. 두 번 돌리거나 심사를 마친 뒤에는 못 돌린다")
    void turnsNewApplicationIntoReopening() {
        OrganizerApplicationForm form = OrganizerFixtures.twelveMonthsForm();
        OrganizerApplication application = OrganizerApplication.submit(99, JUNGHOON, form, NOW);

        assertRejected(OrganizerErrorCode.ORGANIZER_NOT_CLOSED, () -> application.turnIntoReopening(troupe(OrganizerStatus.ACTIVE)));
        application.turnIntoReopening(troupe(OrganizerStatus.CLOSED));
        assertThat(application.organizerId()).isEqualTo(TROUPE);
        assertThat(application.status()).isEqualTo(OrganizerApplicationStatus.UNDER_REVIEW);
        assertRejected(OrganizerErrorCode.APPLICATION_ALREADY_REOPENING,
                () -> application.turnIntoReopening(troupe(OrganizerStatus.CLOSED)));

        OrganizerApplication rejected = OrganizerApplication.submit(99, JUNGHOON, form, NOW);
        rejected.reject(new RejectionReason("정보가 부족함"), NOW);
        assertRejected(OrganizerErrorCode.APPLICATION_ALREADY_REVIEWED,
                () -> rejected.turnIntoReopening(troupe(OrganizerStatus.CLOSED)));
    }
}
