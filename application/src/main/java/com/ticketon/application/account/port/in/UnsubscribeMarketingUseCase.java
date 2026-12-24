package com.ticketon.application.account.port.in;

import java.time.Instant;

/** 메일의 수신 거부 링크로 마케팅 수신을 끊는다. 로그인하지 않는다(docs/12 "마케팅 발송"). */
public interface UnsubscribeMarketingUseCase {

    /**
     * 이미 끊었으면 그대로 두고 끊은 때를 돌려준다.
     *
     * @return 철회한 시각
     * @throws com.ticketon.domain.error.NotFoundException 열쇠가 틀렸거나 탈퇴한 계정이면(UNSUBSCRIBE_LINK_INVALID)
     */
    Instant unsubscribe(String key);
}
