package com.ticketon.domain.checkin;

import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.policy.QuantityPolicy;
import java.time.Instant;
import java.util.Objects;

/**
 * 티켓 없는 입장 기록 — 못 찾은 관객을 운영진이 들여보낸 일(docs/10 "그래도 못 찾으면 — 현장 판단"). 붙일 티켓이 없어 회차에 남긴다. 관객 이름은 남기지 않고,
 * 나중에 설명할 근거로 누가 처리했는지를 남긴다. 행사가 끝나고 30일 뒤 지운다.
 *
 * @param reasonDetail 사유가 기타일 때 적은 글. 다른 사유면 null
 */
public record TicketlessEntry(long eventId, long sessionId, long entranceId, Instant enteredAt, int headCount, TicketlessEntryReason reason,
        String reasonDetail, long staffAccountId) {

    public TicketlessEntry {
        Objects.requireNonNull(enteredAt, "enteredAt");
        Objects.requireNonNull(reason, "reason");
        if (headCount < 1 || headCount > QuantityPolicy.TICKETLESS_ENTRY_MAX_HEAD_COUNT) {
            throw new RuleViolationException(CheckinErrorCode.TICKETLESS_ENTRY_HEAD_COUNT_OUT_OF_RANGE, "인원 " + headCount);
        }
        reasonDetail = reason == TicketlessEntryReason.OTHER && reasonDetail != null ? reasonDetail.strip() : null;
        if (reason == TicketlessEntryReason.OTHER && (reasonDetail == null || reasonDetail.isEmpty()
                || reasonDetail.length() > QuantityPolicy.TICKETLESS_ENTRY_REASON_MAX_LENGTH)) {
            throw new RuleViolationException(CheckinErrorCode.TICKETLESS_ENTRY_REASON_REQUIRED, "회차 " + sessionId);
        }
    }
}
