package com.ticketon.application.admin.port.in;

import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.notification.MarketingMail;

/** 관리자가 마케팅 수신에 동의한 관객에게 신규 행사 소식을 메일로 보낸다(docs/12 "마케팅 발송"). */
public interface SendMarketingMailUseCase {

    MarketingOverviewResult overview(AccountRef admin);

    /** 보내기 전에 관리자 자신에게 한 통 보내 본다. 발송 기록에 남기지 않는다. */
    void sendTest(AccountRef admin, MarketingMail mail);

    /**
     * 지금 동의한 사람 모두에게 보내기로 하고 조작 기록을 남긴다. 메일은 배치가 나눠 보낸다.
     *
     * @return 받을 사람 수
     * @throws com.ticketon.domain.error.RuleViolationException 받을 사람이 없거나(MARKETING_RECIPIENT_NOT_FOUND) 오늘 같은 것을 보냈으면
     *                                                          (MARKETING_MAIL_ALREADY_SENT)
     */
    int send(AccountRef admin, MarketingMail mail);
}
