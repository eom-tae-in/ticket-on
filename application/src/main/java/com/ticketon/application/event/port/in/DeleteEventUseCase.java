package com.ticketon.application.event.port.in;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 행사 삭제 — 들어오는 포트(docs/04 "행사 삭제"). 결제된 예매와 초대권이 한 번도 없었으면 상태와 상관없이 지운다. 작성 중은 운영진 누구나, 판매를 시작한
 * 뒤에는 소유자만 한다. 지운 행사는 목록에서 사라지고, 공유된 링크는 "삭제된 행사입니다"를 보인다. 운영진 조작 기록에 남는다.
 */
public interface DeleteEventUseCase {

    /**
     * @throws PermissionDeniedException 그 주최자에 지금 소속된 운영진이 아니거나 주최자가 활동 중이 아니면
     *                                   ({@link OrganizerErrorCode#NOT_ORGANIZER_STAFF}, {@link OrganizerErrorCode#ORGANIZER_NOT_ACTIVE}),
     *                                   판매를 시작한 행사인데 소유자가 아니면({@link OrganizerErrorCode#OWNER_ONLY_ACTION})
     * @throws NotFoundException         없거나 이미 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     * @throws RuleViolationException    티켓이 한 번이라도 있었으면({@link EventErrorCode#EVENT_HAD_TICKETS}), 지금 예매 중인 관객이 있으면
     *                                   ({@link EventErrorCode#EVENT_BEING_BOOKED})
     */
    void delete(DeleteEventCommand command);
}
