package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;

/** 주최자에게 수정을 요청하고 고친 것을 확인한다 — 들어오는 포트(docs/01 "수정 요청"). */
public interface HandleEventCorrectionUseCase {

    /**
     * 수정을 요청하고 운영진에게 메일로 알린다. 그 행사의 기다리는 신고는 "조치했습니다"로 닫힌다.
     *
     * @throws NotFoundException      없는 행사면
     * @throws RuleViolationException 주최자가 고칠 수 없는 행사면({@link EventErrorCode#CORRECTION_NOT_POSSIBLE}), 기한이 지난 날이면
     *                                ({@link EventErrorCode#CORRECTION_DUE_DATE_IN_PAST})
     */
    void request(RequestEventCorrectionCommand command);

    /** @throws NotFoundException 없는 요청이면({@link EventErrorCode#CORRECTION_NOT_FOUND}) */
    EventCorrectionReviewResult get(AccountRef admin, long correctionId);

    /** 고쳐진 것을 확인하고 끝낸다. @throws RuleViolationException 이미 끝난 요청이면({@link EventErrorCode#CORRECTION_ALREADY_CLOSED}) */
    void confirm(AccountRef admin, long correctionId);

    /**
     * 덜 고쳐져 다시 요청한다 — 이 요청을 끝내고 같은 곳에 새 요청을 보낸다. 기한은 다시 기본으로 센다.
     *
     * @throws RuleViolationException {@link #confirm}, {@link #request}와 같다
     */
    void requestAgain(AccountRef admin, long correctionId, String content);
}
