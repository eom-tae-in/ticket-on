package com.ticketon.application.admin.port.in;

import com.ticketon.application.admin.query.AudienceFacts;
import com.ticketon.domain.account.AudienceAccount;

/** 관리자가 찾은 관객 — 정지 이력은 계정이 갖는다. */
public record FoundAudienceResult(AudienceAccount account, AudienceFacts facts) {
}
