package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountErrorCode;
import com.ticketon.domain.account.AccountRef;

/** 관리자가 관객을 찾아 이용을 정지하고 푼다 — 들어오는 포트(docs/01 "관객 이용 정지", docs/13 "사용자 찾기"). */
public interface ManageAudienceUseCase {

    /**
     * 이메일이나 전화번호가 똑같은 관객 하나를 찾는다. 일부만 적어서는 찾지 않는다.
     *
     * @throws com.ticketon.domain.error.NotFoundException 없으면({@link AccountErrorCode#AUDIENCE_NOT_FOUND})
     */
    FoundAudienceResult find(AccountRef admin, String emailOrPhoneNumber);

    /**
     * 새 예매 · 변경 · 신고를 막고 사유를 메일로 알린다. 로그인과 이미 산 표는 그대로다.
     *
     * @throws com.ticketon.domain.error.RuleViolationException 이미 정지했거나({@link AccountErrorCode#AUDIENCE_ALREADY_SUSPENDED}) 활동 중이
     *                                                          아니면({@link AccountErrorCode#AUDIENCE_NOT_ACTIVE})
     */
    void suspend(AccountRef admin, long audienceAccountId, String reason);

    /** @throws com.ticketon.domain.error.RuleViolationException 정지 중이 아니면({@link AccountErrorCode#AUDIENCE_NOT_SUSPENDED}) */
    void lift(AccountRef admin, long audienceAccountId);
}
