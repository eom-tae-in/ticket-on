package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Objects;

/**
 * 미리보기 링크 발급 입력.
 *
 * @param actingStaff 미리보기를 여는 운영진과 주최자
 * @param eventId     행사 id
 */
public record IssueEventPreviewLinkCommand(ActingStaff actingStaff, long eventId) {

    public IssueEventPreviewLinkCommand {
        Objects.requireNonNull(actingStaff, "actingStaff");
    }
}
