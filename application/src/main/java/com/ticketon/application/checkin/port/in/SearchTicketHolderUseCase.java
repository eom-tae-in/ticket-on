package com.ticketon.application.checkin.port.in;

/** 수동 검색 — 관객 휴대폰이 꺼졌거나 QR이 안 읽힐 때 이름과 연락처로 표를 찾는다. */
public interface SearchTicketHolderUseCase {

    ManualSearchResult search(SearchTicketHolderCommand command);
}
