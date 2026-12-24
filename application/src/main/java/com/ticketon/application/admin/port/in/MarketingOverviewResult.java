package com.ticketon.application.admin.port.in;

import com.ticketon.application.account.query.SentMarketingMail;
import com.ticketon.common.ServiceSender;
import java.util.List;

/**
 * 마케팅 발송 화면.
 *
 * @param recipients 지금 보내면 받을 사람 수
 * @param sender     메일 끝에 붙는 보낸 곳
 * @param recent     최근에 보낸 것부터
 */
public record MarketingOverviewResult(int recipients, ServiceSender sender, List<SentMarketingMail> recent) {

    public MarketingOverviewResult {
        recent = List.copyOf(recent);
    }
}
