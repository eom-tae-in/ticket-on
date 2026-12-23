package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.GetPublicEventListQuery;
import com.ticketon.application.event.port.in.GetPublicEventListUseCase;
import com.ticketon.application.event.port.in.PublicEventListResult;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.event.port.out.PublicEventListQueryPort;
import com.ticketon.application.event.query.PublicEventPage;
import com.ticketon.application.event.query.PublicEventSummary;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공개 행사 목록 — 조회 포트가 돌려준 카드에 포스터 주소를 붙인다. */
@Service
public class GetPublicEventListService implements GetPublicEventListUseCase {

    /** 한 쪽의 카드 수 — 두 칸 격자가 꽉 차는 짝수. */
    static final int PAGE_SIZE = 20;

    private final PublicEventListQueryPort eventListQueryPort;
    private final EventPosterStoragePort posterStorage;
    private final Clock clock;

    public GetPublicEventListService(PublicEventListQueryPort eventListQueryPort, EventPosterStoragePort posterStorage, Clock clock) {
        this.eventListQueryPort = eventListQueryPort;
        this.posterStorage = posterStorage;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PublicEventListResult get(GetPublicEventListQuery query) {
        int offset = Math.multiplyExact(query.page() - 1, PAGE_SIZE);
        PublicEventPage page = eventListQueryPort.find(query.condition(), clock.instant(), offset, PAGE_SIZE);
        return new PublicEventListResult(page.events().stream().map(this::resultOf).toList(), page.totalCount(),
                offset + page.events().size() < page.totalCount());
    }

    private PublicEventListResult.PublicEvent resultOf(PublicEventSummary event) {
        return new PublicEventListResult.PublicEvent(event.publicAddress(), event.title(), event.type(),
                event.poster() == null ? null : posterStorage.publicUrlOf(event.poster()), event.firstDate(), event.lastDate(),
                event.venueName(), event.organizerName(), event.badge());
    }
}
