package com.ticketon.application.account.port.out;

import com.ticketon.domain.account.MarketingUnsubscribeKey;
import java.util.OptionalLong;

/** 수신 거부 링크의 열쇠. 계정마다 하나다. */
public interface MarketingUnsubscribeKeyRepository {

    /** 그 계정의 열쇠. 없으면 새 열쇠를 저장하고 돌려준다. */
    MarketingUnsubscribeKey findOrAdd(long audienceAccountId, MarketingUnsubscribeKey newKey);

    /** 그 열쇠의 관객 계정. */
    OptionalLong findAccountId(MarketingUnsubscribeKey key);
}
