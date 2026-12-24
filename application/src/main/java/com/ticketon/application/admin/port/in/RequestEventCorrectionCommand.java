package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.EventChangeHistoryTarget;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * 수정 요청의 입력.
 *
 * @param target  고칠 곳
 * @param dueDate 기한. 정하지 않았으면 비어 있다 — 요청한 날부터 3일 뒤로 한다
 */
public record RequestEventCorrectionCommand(AccountRef admin, long eventId, EventChangeHistoryTarget target, String content,
        Optional<LocalDate> dueDate) {

    public RequestEventCorrectionCommand {
        Objects.requireNonNull(admin, "admin");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(content, "content");
        Objects.requireNonNull(dueDate, "dueDate");
    }
}
