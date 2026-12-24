package com.ticketon.application.stats.query;

import com.ticketon.domain.checkin.TicketlessEntryReason;
import java.time.Instant;

/**
 * 티켓 없이 입장한 한 건.
 *
 * @param reasonDetail  사유가 기타일 때 적은 글. 다른 사유면 null
 * @param staffNickname 처리한 운영진. 탈퇴했어도 남는다
 */
public record TicketlessEntryRow(Instant enteredAt, long entranceId, int headCount, TicketlessEntryReason reason, String reasonDetail,
        String staffNickname) {
}
