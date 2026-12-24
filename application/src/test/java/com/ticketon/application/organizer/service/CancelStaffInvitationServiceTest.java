package com.ticketon.application.organizer.service;

import static com.ticketon.application.organizer.service.OrganizerStaffScene.DOHYUN_EMAIL;
import static com.ticketon.application.organizer.service.OrganizerStaffScene.JUNGHOON;
import static com.ticketon.application.organizer.service.OrganizerStaffScene.NOW;
import static com.ticketon.application.organizer.service.OrganizerStaffScene.PLANNER;
import static com.ticketon.application.organizer.service.OrganizerStaffScene.YEOREUM;
import static com.ticketon.application.organizer.service.OrganizerStaffScene.acting;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.ticketon.application.organizer.port.in.CancelStaffInvitationCommand;
import com.ticketon.application.organizer.port.in.InviteOperatorCommand;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.error.DomainException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.StaffAction;
import java.time.Duration;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 박정훈(극단 열두달 소유자)이 이도현에게 보낸 초대를 거둔다({@link OrganizerStaffScene}). */
@DisplayName("운영자 초대 취소 유스케이스")
class CancelStaffInvitationServiceTest {

    private final OrganizerStaffScene scene = new OrganizerStaffScene();
    private final CancelStaffInvitationService service = scene.cancelStaffInvitationService();

    private long invitationId;

    @BeforeEach
    void inviteDohyun() {
        invitationId = invite();
        scene.clock.advance(Duration.ofHours(1));
    }

    private long invite() {
        return scene.inviteOperatorService()
                .invite(new InviteOperatorCommand(acting(JUNGHOON, scene.twelveMonths), EmailAddress.of(DOHYUN_EMAIL)))
                .invitationId();
    }

    private void cancel(long staffAccountId, long organizerId, long targetInvitationId) {
        service.cancel(new CancelStaffInvitationCommand(acting(staffAccountId, organizerId), targetInvitationId));
    }

    private void assertRejectedWith(Class<? extends DomainException> type, OrganizerErrorCode expectedCode,
            ThrowingCallable action) {
        assertThatExceptionOfType(type)
                .isThrownBy(action)
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(expectedCode));
        assertThat(scene.invitationRepository.findById(invitationId).orElseThrow().expiresAt())
                .isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(scene.recordRepository.records()).hasSize(1);
    }

    @Test
    @DisplayName("소유자가 취소하면 유효 기간이 지금 끝나고 조작 기록이 남으며, 메일은 더 가지 않는다")
    void ownerCancels() {
        cancel(JUNGHOON, scene.twelveMonths, invitationId);

        assertThat(scene.invitationRepository.findById(invitationId).orElseThrow().expiresAt())
                .isEqualTo(NOW.plus(Duration.ofHours(1)));
        assertThat(scene.invitationRepository.lockedReads()).containsExactly(invitationId);
        assertThat(scene.recordRepository.records()).hasSize(2);
        assertThat(scene.recordRepository.records().getLast()).satisfies(record -> {
            assertThat(record.action()).isEqualTo(StaffAction.INVITE_STAFF);
            assertThat(record.targetId()).isEqualTo(invitationId);
            assertThat(record.summary()).isEqualTo("운영자 초대 취소 · dohyun@example.com");
        });
        assertThat(scene.sendNotificationUseCase.sentCommands()).hasSize(1);
    }

    @Test
    @DisplayName("취소한 뒤 같은 이메일로 바로 다시 초대할 수 있다")
    void canInviteAgain() {
        cancel(JUNGHOON, scene.twelveMonths, invitationId);

        assertThat(invite()).isEqualTo(invitationId);
    }

    @Test
    @DisplayName("운영자가 취소하면 403 OWNER_ONLY_ACTION이다")
    void operatorCannotCancel() {
        assertRejectedWith(PermissionDeniedException.class, OrganizerErrorCode.OWNER_ONLY_ACTION,
                () -> cancel(PLANNER, scene.twelveMonths, invitationId));
    }

    @Test
    @DisplayName("없는 초대나 다른 주최자의 초대는 404 STAFF_INVITATION_NOT_FOUND다")
    void invitationOfAnotherOrganizer() {
        assertRejectedWith(NotFoundException.class, OrganizerErrorCode.STAFF_INVITATION_NOT_FOUND,
                () -> cancel(YEOREUM, scene.lateSummer, invitationId));
        assertRejectedWith(NotFoundException.class, OrganizerErrorCode.STAFF_INVITATION_NOT_FOUND,
                () -> cancel(JUNGHOON, scene.twelveMonths, 999));
    }
}
