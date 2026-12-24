package com.ticketon.application.event.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventPublicAddress;
import com.ticketon.domain.event.EventReportReason;
import java.util.Objects;

/**
 * 행사 신고의 입력.
 *
 * @param account 로그인한 관객
 * @param content 직접 적은 내용. 없으면 null
 */
public record ReportEventCommand(AccountRef account, EventPublicAddress publicAddress, EventReportReason reason, String content) {

    public ReportEventCommand {
        Objects.requireNonNull(account, "account");
        Objects.requireNonNull(publicAddress, "publicAddress");
        Objects.requireNonNull(reason, "reason");
    }
}
