package com.ticketon.persistence.event;

import static com.ticketon.persistence.jooq.Tables.EVENT;

import com.ticketon.application.event.port.out.EventStatusTransitionQueryPort;
import com.ticketon.domain.event.EventStatus;
import java.util.Arrays;
import java.util.List;
import org.jooq.DSLContext;
import org.springframework.stereotype.Component;

/** 시간이 상태를 바꿀 수 있는 행사 찾기(event — V19) 어댑터. 어느 상태가 그런지는 도메인({@link EventStatus#movesWithTime})이 정한다. */
@Component
public class EventStatusTransitionQueryAdapter implements EventStatusTransitionQueryPort {

    private static final List<String> MOVING_STATUSES = Arrays.stream(EventStatus.values())
            .filter(EventStatus::movesWithTime)
            .map(Enum::name)
            .toList();

    private final DSLContext dsl;

    public EventStatusTransitionQueryAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public List<Long> findEventIdsMovingWithTime() {
        return dsl.select(EVENT.ID)
                .from(EVENT)
                .where(EVENT.STATUS.in(MOVING_STATUSES))
                .and(EVENT.DELETED_AT.isNull())
                .orderBy(EVENT.ID)
                .fetch(EVENT.ID);
    }
}
