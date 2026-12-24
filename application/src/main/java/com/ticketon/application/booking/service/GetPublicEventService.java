package com.ticketon.application.booking.service;

import com.ticketon.application.booking.port.in.GetPublicEventQuery;
import com.ticketon.application.booking.port.in.GetPublicEventUseCase;
import com.ticketon.application.booking.port.in.PublicEventResult;
import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.event.port.out.EventPreviewTokenRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.OrganizerPageEventQueryPort;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.PermissionDeniedException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerBusinessDetails;
import com.ticketon.domain.organizer.OrganizerStatus;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 행사 상세 — 열 수 있는지 먼저 보고, 행사 · 일정 · 가격 · 잔여를 스냅숏 하나(REPEATABLE READ)로 읽는다. */
@Service
public class GetPublicEventService implements GetPublicEventUseCase {

    private final EventRepository eventRepository;
    private final EventPreviewTokenRepository previewTokenRepository;
    private final EventPageTakedownRepository takedownRepository;
    private final EventPosterStoragePort posterStorage;
    private final OrganizerRepository organizerRepository;
    private final OrganizerPageEventQueryPort organizerPageEventQueryPort;
    private final EventOfferReader eventOfferReader;
    private final Clock clock;

    GetPublicEventService(EventRepository eventRepository, EventPreviewTokenRepository previewTokenRepository,
            EventPageTakedownRepository takedownRepository, EventPosterStoragePort posterStorage, OrganizerRepository organizerRepository,
            OrganizerPageEventQueryPort organizerPageEventQueryPort, EventOfferReader eventOfferReader, Clock clock) {
        this.eventRepository = eventRepository;
        this.previewTokenRepository = previewTokenRepository;
        this.takedownRepository = takedownRepository;
        this.posterStorage = posterStorage;
        this.organizerRepository = organizerRepository;
        this.organizerPageEventQueryPort = organizerPageEventQueryPort;
        this.eventOfferReader = eventOfferReader;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PublicEventResult get(GetPublicEventQuery query) {
        Event event = eventRepository.findByPublicAddress(query.publicAddress()).orElseThrow(() -> new NotFoundException(
                eventRepository.isDeleted(query.publicAddress()) ? EventErrorCode.EVENT_DELETED : EventErrorCode.EVENT_NOT_FOUND, "공개 주소"));
        long eventId = event.id().orElseThrow();
        boolean preview = query.byAdmin()
                || query.previewToken() != null && previewTokenRepository.matches(eventId, query.previewToken());
        if (!preview) {
            requireViewable(event, query);
            requireNotTakenDown(eventId);
        }
        EventOffer offer = eventOfferReader.read(event, clock.instant());
        Organizer organizer = organizerRepository.findById(event.organizerId()).orElseThrow();
        return new PublicEventResult(offer.now(), preview, offer.status(), event.bookingSettings().bookingOpensAt(), offer.pauseReason(),
                offer.endedOn(), event.publicAddress().value(), event.basicInformation(),
                event.poster().map(posterStorage::publicUrlOf).orElse(null), event.bookingSettings().ageRestriction().minimumAge(),
                event.bookingSettings().seatsPerSelection().maxSeats(), offer.sessionMode(), offer.defaultOperatingHours(), offer.sessions(),
                offer.zones(), offer.bundles(), event.cancellationPolicy().tiers(), event.organizerId(),
                organizer.name().value(), organizer.status() == OrganizerStatus.CLOSED, organizerPageEventQueryPort.countPastEvents(event.organizerId()),
                organizerRepository.findBusinessDetails(event.organizerId()).flatMap(OrganizerBusinessDetails::businessInformation).orElse(null));
    }

    /** 관리자가 내린 페이지는 산 사람에게도 열리지 않는다. 티켓은 내 티켓에서 그대로 본다. */
    private void requireNotTakenDown(long eventId) {
        if (takedownRepository.findActive(eventId).isPresent()) {
            throw new NotFoundException(EventErrorCode.EVENT_PAGE_TAKEN_DOWN, "행사 " + eventId);
        }
    }

    /** 작성 중 행사는 미리보기 링크로만 열린다. 그 밖에는 없는 행사다(docs/01 "작성 중 · 삭제된 행사"). */
    private static void requireViewable(Event event, GetPublicEventQuery query) {
        if (!event.status().hasStartedSales()) {
            throw new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "공개 주소 — 작성 중");
        }
        if (!event.visibility().isViewableWith(query.viewingPass())) {
            throw new PermissionDeniedException(EventErrorCode.EVENT_PASSWORD_NEEDED, "행사 " + event.id().orElseThrow());
        }
    }
}
