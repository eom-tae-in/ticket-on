package com.ticketon.application.event.port.in;

import java.util.List;

/** 좌석 템플릿 목록 — 들어오는 포트. 고르기 전에 이름 · 좌석 수 · 블록 모양을 보인다(docs/02 "템플릿 우선"). */
public interface GetSeatingTemplatesUseCase {

    /** 작은 규모부터, 빈 캔버스는 맨 뒤. */
    List<SeatingTemplateResult> get();
}
