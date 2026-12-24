package com.ticketon.application.account.service;

import com.ticketon.application.account.port.out.MarketingUnsubscribeKeyRepository;
import com.ticketon.common.TokenGenerator;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.account.MarketingUnsubscribeKey;
import org.springframework.stereotype.Component;

/** 받는 사람마다 다른 수신 거부 주소. */
@Component
class MarketingUnsubscribeLinks {

    private static final String PAGE = "/unsubscribe/";

    private final MarketingUnsubscribeKeyRepository keyRepository;
    private final TokenGenerator tokenGenerator;
    private final WebAddress webAddress;

    MarketingUnsubscribeLinks(MarketingUnsubscribeKeyRepository keyRepository, TokenGenerator tokenGenerator, WebAddress webAddress) {
        this.keyRepository = keyRepository;
        this.tokenGenerator = tokenGenerator;
        this.webAddress = webAddress;
    }

    String linkOf(long audienceAccountId) {
        MarketingUnsubscribeKey key = keyRepository.findOrAdd(audienceAccountId,
                new MarketingUnsubscribeKey(tokenGenerator.urlSafe(MarketingUnsubscribeKey.LENGTH)));
        return webAddress.page(PAGE + key.value());
    }
}
