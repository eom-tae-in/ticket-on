package com.ticketon.application.invitation.port.in;

/**
 * 초대권 받는 사람에게 행사 일을 알린다(docs/09 "회차가 취소되거나 바뀌면") — 위 층의 흐름(회차 취소 · 연기 · 시간 변경 등)이 부른다. 화면에서는 부르지
 * 않는다.
 */
public interface NotifyInvitationGuestsUseCase {

    /** 문자 · 이메일로 보낸 초대권은 같은 수단으로 알리고, 링크만 복사한 초대권은 "직접 알려야 할 초대권"으로 남긴다. */
    void notifyGuests(NotifyInvitationGuestsCommand command);
}
