package com.ticketon.application.stats.port.in;

import com.ticketon.application.organizer.port.in.ActingStaff;
import java.util.Map;

/** 오늘 입구마다 들어온 티켓 수 — 검표 설정의 입구 목록 옆에 보인다. 운영진만 본다. */
public interface GetTodayEntrancesUseCase {

    /** 입구 id마다의 수. 아직 아무도 들어오지 않은 입구는 없다. */
    Map<Long, Integer> todayEntrances(ActingStaff actingStaff, long eventId);
}
