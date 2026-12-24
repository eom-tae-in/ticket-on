package com.ticketon.application.account.port.in;

/** 관리자가 보내기로 한 광고 메일을 아직 받지 못한 사람에게 나눠 보낸다. */
public interface SendWaitingMarketingMailsUseCase {

    /** 한 번에 보낼 만큼 보낸다. 그사이 철회했거나 정지되거나 탈퇴한 사람에게는 보내지 않는다. @return 보낸 수 */
    int sendWaiting();
}
