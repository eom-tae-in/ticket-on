package com.ticketon.application.stats.query;

/** 한 회차에 들어올 수 있던 티켓 수 — 예매와 초대권을 나눈다. */
public record TicketsToEnter(int booked, int invited) {
}
