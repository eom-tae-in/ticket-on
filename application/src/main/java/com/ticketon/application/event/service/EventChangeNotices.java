package com.ticketon.application.event.service;

import com.ticketon.application.event.port.in.ChangeComparison;
import com.ticketon.application.event.port.in.ChangeNoticeRequiredException;
import com.ticketon.application.event.port.out.EventAudiencePort;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.common.WebAddress;
import com.ticketon.domain.event.ChangeNoticeDecision;
import com.ticketon.domain.event.ChangeNoticeTarget;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventPoster;
import com.ticketon.domain.event.NoticeableChange;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * "예매자에게 알릴까요?" — 행사를 고치는 유스케이스가 저장하기 전에 {@link #recipientsOf}로 알릴 사람을 정하고, 저장한 뒤 {@link #send}로 보낸다
 * (docs/04 "예매자에게 알리기"). 예매자가 없으면 알릴 사람이 없어 묻지 않는다.
 */
@Component
class EventChangeNotices {

    private final EventAudiencePort audiencePort;
    private final EventPosterStoragePort posterStorage;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final WebAddress webAddress;

    EventChangeNotices(EventAudiencePort audiencePort, EventPosterStoragePort posterStorage,
            SendNotificationUseCase sendNotificationUseCase, WebAddress webAddress) {
        this.audiencePort = audiencePort;
        this.posterStorage = posterStorage;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.webAddress = webAddress;
    }

    /**
     * 이 변경을 알릴 예매자.
     *
     * @param decision 주최자가 고른 답. 아직 고르지 않았으면 null
     * @return 관객 계정 id. 알리지 않으면 비어 있다
     * @throws ChangeNoticeRequiredException 큰 변경인데 고르지 않았으면. 저장하기 전에 부르므로 아무것도 바뀌지 않는다
     */
    List<Long> recipientsOf(long eventId, List<NoticeableChange> changes, ChangeNoticeDecision decision) {
        boolean mustDecide = decision == null && NoticeableChange.requireDecision(changes);
        if (changes.isEmpty() || decision != ChangeNoticeDecision.NOTIFY && !mustDecide) {
            return List.of();
        }
        List<Long> audience = audiencePort.findAudienceWithTickets(eventId);
        if (mustDecide && !audience.isEmpty()) {
            throw new ChangeNoticeRequiredException(changes.stream().map(this::comparisonOf).toList(), audience.size());
        }
        return audience;
    }

    void send(Event event, List<NoticeableChange> changes, List<Long> recipients) {
        recipients.forEach(audienceAccountId -> sendNotificationUseCase.send(
                EventInformationChangedNotice.of(event, changes, audienceAccountId, webAddress)));
    }

    private ChangeComparison comparisonOf(NoticeableChange change) {
        if (change.target() == ChangeNoticeTarget.POSTER) {
            return new ChangeComparison(change.target(), posterStorage.publicUrlOf(new EventPoster(change.before())), null);
        }
        return new ChangeComparison(change.target(), change.before(), change.after());
    }
}
