package com.ticketon.application.eventchange.port.in;

/**
 * 출연자 변경 알림 — 들어오는 포트(docs/04 "출연자 변경"). 소유자만 한다. 공연은 그대로 하고 자동으로 환불하지 않는다. 이미 산 사람은 공제 없이 취소하고
 * 10%를 배상받을 수 있고, 묶음권은 그날만 포기할 수 있다.
 */
public interface AnnouncePerformerChangeUseCase {

    /** 보내기 전에 보는 것 — 누구에게 가는지. 거절은 {@link #announce}와 같다. */
    PerformerChangePreviewResult preview(EventSessionQuery query);

    /**
     * 알림은 저장이 끝난 뒤 이어서 나간다. 한 회차에 여러 번 알릴 수 있다.
     *
     * @throws com.ticketon.domain.error.PermissionDeniedException 소유자가 아니면
     * @throws com.ticketon.domain.error.NotFoundException         없는 행사 · 회차면
     * @throws com.ticketon.domain.error.RuleViolationException    취소했거나 이미 시작한(종일형은 끝난) 회차면, 출연 칸이 있는 회차인데 바뀐 출연을 적지
     *                                                             않았으면
     */
    PerformerChangeAnnouncedResult announce(AnnouncePerformerChangeCommand command);
}
