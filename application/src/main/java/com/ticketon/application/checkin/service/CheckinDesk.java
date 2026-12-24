package com.ticketon.application.checkin.service;

import com.ticketon.domain.checkin.CheckinErrorCode;
import com.ticketon.domain.checkin.CheckinHours;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Entrance;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventEntrances;
import com.ticketon.domain.event.EventSchedule;
import java.util.Optional;

/**
 * 한 기기가 검표하는 자리 — 확인을 마친 행사와 고른 입구.
 *
 * @param staffAccountId 운영진이면 그 계정 id, 검표 계정이면 null
 */
record CheckinDesk(Event event, EventSchedule schedule, EventEntrances entrances, Long chosenEntranceId, Long staffAccountId) {

    long eventId() {
        return schedule.eventId();
    }

    CheckinHours hours() {
        return new CheckinHours(event, schedule);
    }

    /** 고른 입구. 고르지 않았거나 그 사이 운영진이 지웠으면 비어 있다. */
    Optional<Entrance> chosenEntrance() {
        return entrances.entrances().stream()
                .filter(entrance -> chosenEntranceId != null && entrance.id().orElseThrow() == chosenEntranceId)
                .findFirst();
    }

    /** 입장을 기록할 입구 — 고르지 않으면 검표할 수 없다. */
    Entrance requireEntrance() {
        return chosenEntrance().orElseThrow(() -> new RuleViolationException(CheckinErrorCode.CHECKIN_ENTRANCE_NOT_CHOSEN,
                "행사 " + eventId() + ", 입구 " + chosenEntranceId));
    }
}
