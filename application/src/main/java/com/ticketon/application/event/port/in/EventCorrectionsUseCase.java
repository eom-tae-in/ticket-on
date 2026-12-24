package com.ticketon.application.event.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventErrorCode;
import java.util.List;

/** 주최자가 받은 관리자의 수정 요청 — 들어오는 포트(docs/01 "수정 요청"). 행사 운영 화면 위에 띄우고, 고친 뒤 [수정 완료]로 알린다. */
public interface EventCorrectionsUseCase {

    /** 끝나지 않은 요청 — 요청한 순서. 운영진 누구나 본다. */
    List<EventCorrectionRequest> open(ActingStaff actingStaff, long eventId);

    /**
     * [수정 완료] — 관리자의 처리 목록에 확인할 일로 올라간다. 행사를 고칠 수 있는 운영진 누구나 한다.
     *
     * @throws NotFoundException      그 행사의 요청이 아니면({@link EventErrorCode#CORRECTION_NOT_FOUND})
     * @throws RuleViolationException 이미 알렸거나 끝난 요청이면({@link EventErrorCode#CORRECTION_NOT_AWAITED})
     */
    void fix(ActingStaff actingStaff, long eventId, long correctionId);
}
