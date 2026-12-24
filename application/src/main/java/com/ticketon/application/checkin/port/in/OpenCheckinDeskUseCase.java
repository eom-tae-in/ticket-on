package com.ticketon.application.checkin.port.in;

/** 검표 화면 열기 — 검표 계정과 운영진이 같은 화면을 쓴다(docs/13 "4. 검표"). */
public interface OpenCheckinDeskUseCase {

    CheckinDeskResult open(CheckinDevice device);
}
