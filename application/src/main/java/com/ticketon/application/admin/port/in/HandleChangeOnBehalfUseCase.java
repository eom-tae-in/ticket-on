package com.ticketon.application.admin.port.in;

import com.ticketon.application.eventchange.port.in.DelayImpactResult;
import com.ticketon.application.eventchange.port.in.DelayRefundResult;
import com.ticketon.application.eventchange.port.in.PerformerChangeAnnouncedResult;
import com.ticketon.application.eventchange.port.in.PerformerChangePreviewResult;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.event.SessionPerformers;
import java.time.Instant;
import java.util.Optional;

/**
 * 주최자가 하지 않은 공연 지연 처리와 출연자 변경 알림을 관리자가 대신 한다(docs/01 "신고"). 기한과 대상, 관객이 받는 것은 주최자가 했을 때와 같다. 운영진에게
 * 메일로 알리고, 그 행사의 기다리는 신고를 "조치했습니다"로 닫는다.
 */
public interface HandleChangeOnBehalfUseCase {

    DelayImpactResult previewDelay(AccountRef admin, long eventId, long sessionId);

    DelayRefundResult handleDelay(AccountRef admin, long eventId, long sessionId, Instant actualStart);

    PerformerChangePreviewResult previewPerformerChange(AccountRef admin, long eventId, long sessionId);

    PerformerChangeAnnouncedResult announcePerformerChange(AccountRef admin, long eventId, long sessionId, String description,
            Optional<SessionPerformers> performers);
}
