package com.ticketon.persistence.invitation;

import static com.ticketon.persistence.jooq.Tables.INVITATION;
import static com.ticketon.persistence.jooq.Tables.INVITATION_DIRECT_NOTICE;

import com.ticketon.application.invitation.port.out.DirectInvitationNoticeRepository;
import com.ticketon.domain.invitation.DirectInvitationNotice;
import com.ticketon.persistence.jooq.tables.records.InvitationDirectNoticeRecord;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 직접 알려야 할 초대권 저장소(invitation_direct_notice — V39) 어댑터. */
@Component
public class DirectInvitationNoticePersistenceAdapter implements DirectInvitationNoticeRepository {

    private final DSLContext dsl;

    public DirectInvitationNoticePersistenceAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public void addAll(List<DirectInvitationNotice> notices) {
        dsl.batchInsert(notices.stream().map(notice -> {
            InvitationDirectNoticeRecord row = dsl.newRecord(INVITATION_DIRECT_NOTICE);
            row.setInvitationId(notice.invitationId());
            row.setSummary(notice.summary());
            row.setCreatedAt(notice.createdAt().atOffset(ZoneOffset.UTC));
            return row;
        }).toList()).execute();
    }

    @Override
    public void update(DirectInvitationNotice notice) {
        long noticeId = notice.id().orElseThrow(() -> new IllegalArgumentException("저장 전 기록은 고쳐 쓸 수 없습니다"));
        dsl.update(INVITATION_DIRECT_NOTICE)
                .set(INVITATION_DIRECT_NOTICE.CONFIRMED_AT, notice.confirmedAt().map(time -> time.atOffset(ZoneOffset.UTC)).orElse(null))
                .where(INVITATION_DIRECT_NOTICE.ID.eq(noticeId))
                .execute();
    }

    @Override
    public Optional<DirectInvitationNotice> findById(long noticeId) {
        return dsl.selectFrom(INVITATION_DIRECT_NOTICE).where(INVITATION_DIRECT_NOTICE.ID.eq(noticeId))
                .fetchOptional(DirectInvitationNoticePersistenceAdapter::toNotice);
    }

    @Override
    public List<DirectInvitationNotice> findUnconfirmedByEventId(long eventId) {
        return dsl.select(INVITATION_DIRECT_NOTICE.fields())
                .from(INVITATION_DIRECT_NOTICE)
                .join(INVITATION).on(INVITATION.ID.eq(INVITATION_DIRECT_NOTICE.INVITATION_ID))
                .where(INVITATION.EVENT_ID.eq(eventId))
                .and(INVITATION_DIRECT_NOTICE.CONFIRMED_AT.isNull())
                .orderBy(INVITATION_DIRECT_NOTICE.ID)
                .fetchInto(INVITATION_DIRECT_NOTICE)
                .map(DirectInvitationNoticePersistenceAdapter::toNotice);
    }

    private static DirectInvitationNotice toNotice(InvitationDirectNoticeRecord row) {
        return DirectInvitationNotice.restore(row.getId(), row.getInvitationId(), row.getSummary(), row.getCreatedAt().toInstant(),
                row.getConfirmedAt() == null ? null : row.getConfirmedAt().toInstant());
    }
}
