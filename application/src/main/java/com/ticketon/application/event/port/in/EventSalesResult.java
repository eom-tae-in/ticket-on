package com.ticketon.application.event.port.in;

import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SalesResumeOption;
import java.time.Instant;
import java.util.Objects;

/**
 * 행사의 판매 상태 — 행사 운영 화면의 [판매 중단] · [재개]가 쓴다(docs/04 "판매 중단").
 *
 * @param status       지금 시각을 반영한 행사 상태
 * @param pausable     [판매 중단]을 누를 수 있는지
 * @param resumeOption [재개] 버튼을 보일지, 누를 수 있는지
 * @param pausedAt     주최자가 멈춘 시각. 주최자가 멈춘 상태가 아니면 null
 * @param pauseReason  주최자가 적은 사유. 없으면 null
 */
public record EventSalesResult(EventStatus status, boolean pausable, SalesResumeOption resumeOption, Instant pausedAt, String pauseReason) {

    public EventSalesResult {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(resumeOption, "resumeOption");
    }
}
