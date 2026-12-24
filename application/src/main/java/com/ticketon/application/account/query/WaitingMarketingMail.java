package com.ticketon.application.account.query;

import com.ticketon.domain.notification.MarketingMail;

/** 한 사람에게 보낼 광고 메일 한 통. */
public record WaitingMarketingMail(long marketingMailId, long audienceAccountId, MarketingMail mail) {
}
