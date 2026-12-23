package com.ticketon.application.event.port.in;

import com.ticketon.application.event.query.PublicEventListCondition;
import java.util.Objects;

/**
 * @param page 몇째 쪽인지 — 1부터
 */
public record GetPublicEventListQuery(PublicEventListCondition condition, int page) {

    public GetPublicEventListQuery {
        Objects.requireNonNull(condition, "condition");
        if (page < 1) {
            throw new IllegalArgumentException("쪽은 1부터입니다: " + page);
        }
    }
}
