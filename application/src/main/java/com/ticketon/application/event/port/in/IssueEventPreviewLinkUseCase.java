package com.ticketon.application.event.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 미리보기 링크 발급(위저드 7단계) — 들어오는 포트. 판매를 시작하기 전에 관객 화면을 확인하는 링크다. 그 링크로는 예매되지 않는다(docs/03). 행사마다
 * 하나라 다시 불러도 같은 링크다 — 동료에게 보낸 링크가 죽지 않게. 운영진 누구나 하고, 행사를 바꾸지 않으므로 조작 기록을 남기지 않는다.
 */
public interface IssueEventPreviewLinkUseCase {

    /**
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE})
     * @throws NotFoundException         없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     */
    EventPreviewLinkResult issue(IssueEventPreviewLinkCommand command);
}
