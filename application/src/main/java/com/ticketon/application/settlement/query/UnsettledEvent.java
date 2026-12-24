package com.ticketon.application.settlement.query;

import com.ticketon.domain.event.EventStatus;
import java.util.Objects;

/** 정산이 끝나지 않아 주최자를 닫지 못하게 하는 행사 하나. */
public record UnsettledEvent(long eventId, String title, EventStatus status) {

    public UnsettledEvent {
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(status, "status");
    }
}
