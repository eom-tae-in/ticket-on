package com.ticketon.domain.invitation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.domain.ticket.QrKey;
import com.ticketon.domain.ticket.Ticket;
import com.ticketon.domain.ticket.TicketCancellation;
import com.ticketon.domain.ticket.TicketCancellationReason;
import com.ticketon.domain.ticket.TicketErrorCode;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("초대권 — 받는 사람 하나에 하나, 티켓 N장의 부모")
class InvitationTest {

    private static final long EVENT_ID = 7L;
    private static final long R_ZONE = 1L;
    private static final long STANDING_ZONE = 3L;
    private static final Instant NOW = Instant.parse("2027-05-01T03:00:00Z");
    private static final ContactPoint PHONE = ContactPoint.phoneNumberOnly(PhoneNumber.of("010-1234-5678"));
    private static final ContactPoint EMAIL = ContactPoint.emailOnly(EmailAddress.of("press@example.com"));

    private static Invitation invitation(InvitationKind kind, InvitationDelivery delivery, ContactPoint contact) {
        return Invitation.restore(55L, EVENT_ID, new InvitationNumber("552100000091"), kind, InvitationRecipient.of("○○기업"), delivery,
                Optional.ofNullable(contact), new InvitationLinkKey("L".repeat(InvitationLinkKey.LENGTH)), NOW);
    }

    private static Supplier<QrKey> qrKeys() {
        return new Supplier<>() {
            private char next = 'A';

            @Override
            public QrKey get() {
                return new QrKey(String.valueOf(next++).repeat(QrKey.LENGTH));
            }
        };
    }

    /** 저장소가 id를 붙인 티켓. */
    private static Ticket stored(Ticket ticket, long id) {
        return Ticket.restore(id, ticket.parent(), ticket.sequence(), ticket.sessions(), ticket.zoneId(), ticket.seatId().getAsLong(), null,
                ticket.partiallyRefundedAmount(), ticket.deductionExemptionCauses(), ticket.isCompensatedOnCancel(), null,
                ticket.qrKey());
    }

    private static void assertRejected(ThrowingCallable action, InvitationErrorCode expected) {
        assertThatExceptionOfType(RuleViolationException.class).isThrownBy(action)
                .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(expected));
    }

    @Nested
    @DisplayName("발권")
    class Issue {

        @Test
        @DisplayName("단체 — 좌석마다 티켓 한 장이고 번호는 초대권 번호에 순번이 붙는다. 산 값이 없다")
        void group() {
            List<Ticket> tickets = invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null).issueTickets(
                    List.of(InvitedPlace.seat(R_ZONE, 101), InvitedPlace.seat(R_ZONE, 102), InvitedPlace.seat(R_ZONE, 103)), List.of(314L), qrKeys());

            assertThat(tickets).extracting(ticket -> ticket.seatId().getAsLong()).containsExactly(101L, 102L, 103L);
            assertThat(tickets).extracting(Ticket::sequence).containsExactly(1, 2, 3);
            assertThat(tickets).extracting(ticket -> ticket.parent().id()).containsOnly(55L);
            assertThat(tickets).extracting(Ticket::qrKey).doesNotHaveDuplicates();
            assertThat(tickets).allSatisfy(ticket -> assertThat(ticket.price()).isEmpty());
        }

        @Test
        @DisplayName("묶음권 초대 — ○○기업 10명을 사흘 초대하면 30장이 아니라 10장이고, 한 장이 사흘을 가리킨다")
        void bundle() {
            List<Ticket> tickets = invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null).issueTickets(
                    Collections.nCopies(10, InvitedPlace.unseated(STANDING_ZONE)), List.of(503L, 504L, 505L), qrKeys());

            assertThat(tickets).hasSize(10).allSatisfy(ticket -> assertThat(ticket.sessionIds()).containsExactly(503L, 504L, 505L));
        }

        @Test
        @DisplayName("좌석이 있으면 회차는 하나다")
        void seatsInOneSession() {
            assertRejected(() -> invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null).issueTickets(
                    List.of(InvitedPlace.seat(R_ZONE, 101)), List.of(503L, 504L), qrKeys()), InvitationErrorCode.SEATS_NEED_SINGLE_SESSION);
        }

        @Test
        @DisplayName("개별은 한 사람에 한 장이다 — 받는 사람마다 초대권을 따로 만든다")
        void individualHasOneTicket() {
            assertThatIllegalArgumentException().isThrownBy(() -> invitation(InvitationKind.INDIVIDUAL, InvitationDelivery.COPY_LINK, null)
                    .issueTickets(List.of(InvitedPlace.seat(R_ZONE, 101), InvitedPlace.seat(R_ZONE, 102)), List.of(314L), qrKeys()));
        }

        @Test
        @DisplayName("받는 사람 / 용도는 비울 수 없고 사람 이름이 아니어도 된다")
        void recipient() {
            assertThat(InvitationRecipient.isValid("  ")).isFalse();
            assertThat(InvitationRecipient.isValid("가".repeat(51))).isFalse();
            assertThat(InvitationRecipient.of(" 음향 콘솔 ").value()).isEqualTo("음향 콘솔");
        }
    }

    @Nested
    @DisplayName("전달 수단")
    class Delivery {

        @Test
        @DisplayName("링크 복사는 연락처가 없어도 되고, 문자 · 이메일은 그 연락처가 있어야 한다")
        void needsContact() {
            assertThat(issue(InvitationDelivery.COPY_LINK, null).deliveryContact()).isEmpty();
            assertThat(issue(InvitationDelivery.SMS, PHONE).deliveryContact()).contains(PHONE);
            assertRejected(() -> issue(InvitationDelivery.SMS, null), InvitationErrorCode.CONTACT_REQUIRED_FOR_DELIVERY);
            assertRejected(() -> issue(InvitationDelivery.SMS, EMAIL), InvitationErrorCode.CONTACT_REQUIRED_FOR_DELIVERY);
            assertRejected(() -> issue(InvitationDelivery.EMAIL, PHONE), InvitationErrorCode.CONTACT_REQUIRED_FOR_DELIVERY);
        }

        @Test
        @DisplayName("둘 다 적었어도 고른 수단으로만 보낸다")
        void onlyChosenChannel() {
            ContactPoint both = ContactPoint.of(EMAIL.email().orElseThrow(), PHONE.phoneNumber().orElseThrow());

            assertThat(issue(InvitationDelivery.EMAIL, both).deliveryContact()).contains(EMAIL);
        }

        @Test
        @DisplayName("다시 보낼 때 새로 적은 연락처가 남고, 적지 않으면 적어 둔 연락처를 쓴다")
        void resend() {
            Invitation invitation = invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null);
            assertRejected(() -> invitation.deliverBy(InvitationDelivery.EMAIL, Optional.empty()),
                    InvitationErrorCode.CONTACT_REQUIRED_FOR_DELIVERY);

            invitation.deliverBy(InvitationDelivery.EMAIL, Optional.of(EMAIL));
            invitation.deliverBy(InvitationDelivery.EMAIL, Optional.empty());

            assertThat(invitation.delivery()).isEqualTo(InvitationDelivery.EMAIL);
            assertThat(invitation.deliveryContact()).contains(EMAIL);
        }

        private static Invitation issue(InvitationDelivery delivery, ContactPoint contact) {
            return Invitation.issue(EVENT_ID, new InvitationNumber("552100000091"), InvitationKind.INDIVIDUAL, InvitationRecipient.of("김기자"),
                    delivery, Optional.ofNullable(contact), new InvitationLinkKey("L".repeat(InvitationLinkKey.LENGTH)), NOW);
        }
    }

    @Nested
    @DisplayName("회수")
    class Recall {

        @Test
        @DisplayName("고른 티켓만 '초대권 회수'로 취소되고 나머지는 그대로다")
        void some() {
            Invitation invitation = invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null);
            List<Ticket> tickets = invitation.issueTickets(List.of(InvitedPlace.seat(R_ZONE, 101), InvitedPlace.seat(R_ZONE, 102)),
                    List.of(314L), qrKeys());
            Ticket first = stored(tickets.get(0), 1);
            Ticket second = stored(tickets.get(1), 2);

            invitation.recall(List.of(second), NOW);

            assertThat(first.isCancelled()).isFalse();
            assertThat(second.cancellation()).contains(new TicketCancellation(NOW, TicketCancellationReason.INVITATION_RECALLED));
            assertThatExceptionOfType(RuleViolationException.class).isThrownBy(() -> invitation.recall(List.of(second), NOW))
                    .satisfies(exception -> assertThat(exception.errorCode()).isEqualTo(TicketErrorCode.TICKET_ALREADY_CANCELLED));
        }

        @Test
        @DisplayName("남은 티켓이 없으면 이미 회수한 초대권이다")
        void nothingLeft() {
            assertRejected(() -> invitation(InvitationKind.GROUP, InvitationDelivery.COPY_LINK, null).recall(List.of(), NOW),
                    InvitationErrorCode.INVITATION_ALREADY_RECALLED);
        }
    }

    @Test
    @DisplayName("링크 열쇠는 로그에 남지 않는다")
    void linkKeyHidden() {
        assertThat(new InvitationLinkKey("L".repeat(InvitationLinkKey.LENGTH)).toString()).doesNotContain("LLL");
        assertThat(InvitationLinkKey.isValid("짧다")).isFalse();
    }
}
