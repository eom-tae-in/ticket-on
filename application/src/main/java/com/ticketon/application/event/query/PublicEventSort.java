package com.ticketon.application.event.query;

/** 공개 행사 목록의 정렬(docs/13 "목록 화면"). 조회순은 조작이 쉽고 판매율순은 공정하지 않아 만들지 않는다. */
public enum PublicEventSort {

    /** 공연일순 — 아직 예매할 수 있는 가장 가까운 회차 날짜부터. */
    SESSION_DATE,

    /** 최신 등록순 — 판매 시작을 누른 시각이 늦은 것부터. */
    NEWEST
}
