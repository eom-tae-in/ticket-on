package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.event.BlockName;
import com.ticketon.domain.event.ChangeNoticeDecision;
import java.util.Objects;

/**
 * 블록 이름 변경 입력.
 *
 * @param actingStaff 바꾸는 운영진과 주최자
 * @param eventId     행사 id
 * @param blockId     블록 id
 * @param name        새 이름. 비웠으면 null — "블록 N"을 붙인다
 * @param changeNotice 예매자에게 알릴지 고른 답. 고르지 않았으면 null — 큰 변경이면 묻는다(docs/04 "예매자에게 알리기")
 */
public record RenameSeatBlockCommand(ActingStaff actingStaff, long eventId, long blockId, BlockName name,
        ChangeNoticeDecision changeNotice) {

    public RenameSeatBlockCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }

    /** 알릴지 아직 고르지 않은 입력. */
    public RenameSeatBlockCommand(ActingStaff actingStaff, long eventId, long blockId, BlockName name) {
        this(actingStaff, eventId, blockId, name, null);
    }
}
