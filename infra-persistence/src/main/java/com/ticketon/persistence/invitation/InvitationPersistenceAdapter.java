package com.ticketon.persistence.invitation;

import static com.ticketon.persistence.jooq.Tables.INVITATION;

import com.ticketon.application.invitation.port.out.InvitationRepository;
import com.ticketon.domain.account.EmailAddress;
import com.ticketon.domain.account.PhoneNumber;
import com.ticketon.domain.invitation.Invitation;
import com.ticketon.domain.invitation.InvitationDelivery;
import com.ticketon.domain.invitation.InvitationKind;
import com.ticketon.domain.invitation.InvitationLinkKey;
import com.ticketon.domain.invitation.InvitationNumber;
import com.ticketon.domain.invitation.InvitationRecipient;
import com.ticketon.domain.notification.ContactPoint;
import com.ticketon.persistence.jooq.tables.records.InvitationRecord;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Component;

/** 초대권 저장소(invitation — V39) 어댑터. */
@Component
public class InvitationPersistenceAdapter implements InvitationRepository {

    private final DSLContext dsl;

    public InvitationPersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<Invitation> addAll(List<Invitation> invitations) {
        return invitations.stream().map(this::add).toList();
    }

    private Invitation add(Invitation invitation) {
        if (invitation.id().isPresent()) {
            throw new IllegalArgumentException("이미 저장된 초대권입니다: " + invitation.id().get());
        }
        return dsl.insertInto(INVITATION)
                .set(INVITATION.EVENT_ID, invitation.eventId())
                .set(INVITATION.INVITATION_NUMBER, invitation.number().value())
                .set(INVITATION.KIND, invitation.kind().name())
                .set(INVITATION.RECIPIENT, invitation.recipient().value())
                .set(INVITATION.DELIVERY, invitation.delivery().name())
                .set(INVITATION.EMAIL, emailOf(invitation))
                .set(INVITATION.PHONE_NUMBER, phoneNumberOf(invitation))
                .set(INVITATION.LINK_KEY, invitation.linkKey().value())
                .set(INVITATION.ISSUED_AT, invitation.issuedAt().atOffset(ZoneOffset.UTC))
                .returning()
                .fetchSingle(InvitationPersistenceAdapter::toInvitation);
    }

    @Override
    public void update(Invitation invitation) {
        long invitationId = invitation.id().orElseThrow(() -> new IllegalArgumentException("저장 전 초대권은 고쳐 쓸 수 없습니다"));
        dsl.update(INVITATION)
                .set(INVITATION.DELIVERY, invitation.delivery().name())
                .set(INVITATION.EMAIL, emailOf(invitation))
                .set(INVITATION.PHONE_NUMBER, phoneNumberOf(invitation))
                .where(INVITATION.ID.eq(invitationId))
                .execute();
    }

    @Override
    public Optional<Invitation> findById(long invitationId) {
        return dsl.selectFrom(INVITATION).where(INVITATION.ID.eq(invitationId)).fetchOptional(InvitationPersistenceAdapter::toInvitation);
    }

    @Override
    public List<Invitation> findByIds(List<Long> invitationIds) {
        return dsl.selectFrom(INVITATION).where(INVITATION.ID.in(invitationIds)).orderBy(INVITATION.ID).fetch(InvitationPersistenceAdapter::toInvitation);
    }

    @Override
    public Optional<Invitation> findByLinkKey(InvitationLinkKey linkKey) {
        return dsl.selectFrom(INVITATION).where(INVITATION.LINK_KEY.eq(linkKey.value())).fetchOptional(InvitationPersistenceAdapter::toInvitation);
    }

    @Override
    public List<Invitation> findByEventId(long eventId, String recipientKeyword) {
        return dsl.selectFrom(INVITATION)
                .where(INVITATION.EVENT_ID.eq(eventId))
                .and(recipientKeyword.isEmpty() ? DSL.noCondition() : INVITATION.RECIPIENT.containsIgnoreCase(recipientKeyword))
                .orderBy(INVITATION.ID.desc())
                .fetch(InvitationPersistenceAdapter::toInvitation);
    }

    private static Invitation toInvitation(InvitationRecord row) {
        Optional<EmailAddress> email = Optional.ofNullable(row.getEmail()).map(EmailAddress::new);
        Optional<PhoneNumber> phoneNumber = Optional.ofNullable(row.getPhoneNumber()).map(PhoneNumber::new);
        return Invitation.restore(row.getId(), row.getEventId(), new InvitationNumber(row.getInvitationNumber()),
                InvitationKind.valueOf(row.getKind()), new InvitationRecipient(row.getRecipient()), InvitationDelivery.valueOf(row.getDelivery()),
                email.isEmpty() && phoneNumber.isEmpty() ? Optional.empty() : Optional.of(new ContactPoint(email, phoneNumber)),
                new InvitationLinkKey(row.getLinkKey()), row.getIssuedAt().toInstant());
    }

    private static String emailOf(Invitation invitation) {
        return invitation.contact().flatMap(ContactPoint::email).map(EmailAddress::value).orElse(null);
    }

    private static String phoneNumberOf(Invitation invitation) {
        return invitation.contact().flatMap(ContactPoint::phoneNumber).map(PhoneNumber::digits).orElse(null);
    }
}
