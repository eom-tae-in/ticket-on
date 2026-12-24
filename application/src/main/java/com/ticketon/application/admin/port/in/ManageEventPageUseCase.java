package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.EventErrorCode;

/** 행사 페이지 내리기와 다시 올리기 — 들어오는 포트(docs/01 "행사 페이지 내리기"). 관리자만 한다. 산 표는 그대로 유효하다. */
public interface ManageEventPageUseCase {

    /**
     * 페이지를 내리고 판매를 멈춘다. 운영진에게, 아직 하지 않은 공연이 있으면 산 사람에게도 알린다. 기다리는 신고는 "조치했습니다"로 닫힌다.
     *
     * @param reason 주최자에게 그대로 전하는 사유
     * @throws RuleViolationException 작성 중이거나({@link EventErrorCode#EVENT_PAGE_NOT_PUBLISHED}) 이미 내렸으면
     *                                ({@link EventErrorCode#EVENT_PAGE_ALREADY_TAKEN_DOWN})
     */
    void takeDown(AccountRef admin, long eventId, String reason);

    /**
     * 다시 올린다. 판매는 저절로 열리지 않고 주최자가 재개한다.
     *
     * @throws RuleViolationException 내려가 있지 않으면({@link EventErrorCode#EVENT_PAGE_NOT_TAKEN_DOWN})
     */
    void restore(AccountRef admin, long eventId);
}
