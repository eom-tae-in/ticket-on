package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.EventPageTakedown;
import java.util.Optional;

/** 행사 페이지 내리기 저장소(docs/01 "행사 페이지 내리기"). 내리고 올릴 때는 행사 줄을 먼저 잠근다. */
public interface EventPageTakedownRepository {

    void add(EventPageTakedown newTakedown);

    /** 지금 내려가 있으면 그 조치. */
    Optional<EventPageTakedown> findActive(long eventId);

    /** 다시 올린 것을 저장한다. */
    void update(EventPageTakedown restored);
}
