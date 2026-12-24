package com.ticketon.application.invitation.port.out;

import com.ticketon.domain.invitation.DirectInvitationNotice;
import java.util.List;
import java.util.Optional;

/** 직접 알려야 할 초대권 저장소 — 나가는 포트. 지우는 메서드가 없다. */
public interface DirectInvitationNoticeRepository {

    void addAll(List<DirectInvitationNotice> notices);

    /** 알린 때를 지금 값으로 쓴다. */
    void update(DirectInvitationNotice notice);

    Optional<DirectInvitationNotice> findById(long noticeId);

    /** 한 행사에서 아직 알리지 않은 것 — 먼저 생긴 것부터. */
    List<DirectInvitationNotice> findUnconfirmedByEventId(long eventId);
}
