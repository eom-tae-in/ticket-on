package com.ticketon.application.event.port.out;

/** 행사에 표가 팔렸거나 팔리는 중인지 — 나가는 포트. 티켓과 선점은 행사보다 위 층이 가져, 행사는 이 포트로만 묻는다. */
public interface EventTicketHistoryPort {

    /** 티켓(결제된 예매 · 초대권)이 한 번이라도 있었는지. 취소 · 회수된 티켓도 센다. */
    boolean hadTicket(long eventId);

    /** 쓸 수 있는 초대권이 있는지 — 있으면 예매가 열리기 전에도 장소를 승인 없이 바꾸지 못한다(docs/09). */
    boolean hasLiveInvitation(long eventId);

    /** 자리를 잡고 결제로 가는 관객이 지금 있는지 — 끝나지 않은 선점에 담긴 표가 있거나 결제 결과를 확인하는 중이다. */
    boolean isBeingBooked(long eventId);
}
