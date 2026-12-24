package com.ticketon.application.stats.port.in;

/** 입장 현황(docs/11 "입장 현황") — 운영진만 본다. 검표 계정과 관객에게는 보이지 않는다. */
public interface GetEntryStatusUseCase {

    EntryStatusResult get(GetEntryStatusQuery query);
}
