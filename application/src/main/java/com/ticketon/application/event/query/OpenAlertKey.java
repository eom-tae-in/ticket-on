package com.ticketon.application.event.query;

/** 오픈 알림 신청 하나를 가리킨다. 행사와 관객마다 하나다. */
public record OpenAlertKey(long eventId, long audienceAccountId) {
}
