package com.ticketon.application.organizer.port.in;

import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.organizer.OrganizerErrorCode;

/**
 * 보낸 운영자 초대 취소 — 들어오는 포트. 소유자가 잘못 보낸 초대를 거둔다. 받은 사람에게는 유효 기간이 지난 초대가 되고, 같은 이메일로 바로
 * 다시 초대할 수 있다. 운영진 조작 기록에 남는다.
 */
public interface CancelStaffInvitationUseCase {

    /**
     * @throws PermissionDeniedException 취소하는 사람이 그 주최자의 소유자가 아니거나 주최자가 활동 중이 아니면
     * @throws NotFoundException         없는 초대이거나 다른 주최자의 초대면({@link OrganizerErrorCode#STAFF_INVITATION_NOT_FOUND})
     * @throws RuleViolationException    이미 답했거나({@link OrganizerErrorCode#STAFF_INVITATION_ALREADY_ANSWERED}), 유효 기간이 지났으면
     *                                   ({@link OrganizerErrorCode#STAFF_INVITATION_EXPIRED})
     * @throws ConflictException         거의 동시에 받은 사람의 답이 먼저 저장됐으면
     */
    void cancel(CancelStaffInvitationCommand command);
}
