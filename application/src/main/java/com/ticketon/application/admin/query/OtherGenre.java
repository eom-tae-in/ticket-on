package com.ticketon.application.admin.query;

import com.ticketon.domain.event.EventType;
import java.time.Instant;

/**
 * 주최자가 "기타"를 고르고 적은 장르.
 *
 * @param events     그 장르를 적은 행사 수
 * @param lastUsedAt 그 행사들을 마지막으로 고친 때
 */
public record OtherGenre(EventType type, String name, int events, Instant lastUsedAt) {
}
