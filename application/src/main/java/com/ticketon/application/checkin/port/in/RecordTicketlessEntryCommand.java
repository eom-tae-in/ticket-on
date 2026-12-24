package com.ticketon.application.checkin.port.in;

import com.ticketon.domain.checkin.TicketlessEntryReason;
import java.util.Objects;

/** 티켓 없는 입장 입력. {@code reasonDetail}은 사유가 기타일 때 적은 글이고 다른 사유면 null이다. */
public record RecordTicketlessEntryCommand(CheckinDevice device, int headCount, TicketlessEntryReason reason, String reasonDetail) {

    public RecordTicketlessEntryCommand {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(reason, "reason");
    }
}
