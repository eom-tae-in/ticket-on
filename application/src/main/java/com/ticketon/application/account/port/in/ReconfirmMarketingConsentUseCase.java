package com.ticketon.application.account.port.in;

/** 동의한 지 2년이 된 사람에게 마케팅 수신 동의를 다시 알린다. 응답이 없으면 동의가 이어진다(docs/99 A-6). */
public interface ReconfirmMarketingConsentUseCase {

    /** @return 이번에 안내한 수 */
    int notifyDue();
}
