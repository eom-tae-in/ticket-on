package com.ticketon.application.eventchange.port.in;

import com.ticketon.domain.event.SessionPerformers;
import java.util.Optional;

/**
 * 관리자가 주최자 대신 하는 출연자 변경 알림(docs/04 "출연자 변경" — 주최자가 안 알리면). 기한과 대상은 {@link AnnouncePerformerChangeUseCase}와 같다.
 * 권한, 조작 기록, 주최자에게 알리는 일은 관리자 쪽이 맡고, 그 트랜잭션 안에서 부른다.
 */
public interface AnnouncePerformerChangeOnBehalfUseCase {

    PerformerChangePreviewResult previewOnBehalf(long eventId, long sessionId);

    PerformerChangeAnnouncedResult announceOnBehalf(long eventId, long sessionId, String description, Optional<SessionPerformers> performers);
}
