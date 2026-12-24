package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.GetOrganizerPageUseCase;
import com.ticketon.application.event.port.in.OrganizerPageResult;
import com.ticketon.application.event.port.in.OrganizerPageResult.PageEvent;
import com.ticketon.application.event.port.in.OrganizerPageResult.Staff;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.event.port.out.OrganizerPageEventQueryPort;
import com.ticketon.application.event.query.OrganizerPageEvent;
import com.ticketon.application.organizer.port.out.OrganizerLogoStoragePort;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OrganizerStaffRepository;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.organizer.ExternalLink;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.OrganizerPublicProfile;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.StaffMembership;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 주최자 페이지. 닫힌 주최자의 페이지도 남는다. */
@Service
public class GetOrganizerPageService implements GetOrganizerPageUseCase {

    private final OrganizerRepository organizerRepository;
    private final OrganizerStaffRepository staffRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerPageEventQueryPort eventQueryPort;
    private final OrganizerLogoStoragePort logoStorage;
    private final EventPosterStoragePort posterStorage;

    GetOrganizerPageService(OrganizerRepository organizerRepository, OrganizerStaffRepository staffRepository,
            StaffAccountRepository staffAccountRepository, OrganizerPageEventQueryPort eventQueryPort, OrganizerLogoStoragePort logoStorage,
            EventPosterStoragePort posterStorage) {
        this.organizerRepository = organizerRepository;
        this.staffRepository = staffRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.eventQueryPort = eventQueryPort;
        this.logoStorage = logoStorage;
        this.posterStorage = posterStorage;
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizerPageResult get(long organizerId) {
        Organizer organizer = organizerRepository.findById(organizerId)
                .filter(found -> found.status().isPublic())
                .orElseThrow(() -> new NotFoundException(OrganizerErrorCode.ORGANIZER_NOT_FOUND, "주최자 " + organizerId));
        OrganizerPublicProfile profile = organizer.publicProfile();
        List<OrganizerPageEvent> events = eventQueryPort.findEvents(organizerId);
        return new OrganizerPageResult(organizerId, organizer.name().value(), profile.introduction(),
                profile.snsLinks().stream().map(ExternalLink::value).toList(), profile.hasLogo() ? logoStorage.publicUrlOf(profile.logo()) : null,
                organizer.initialAvatar().initial(), organizer.initialAvatar().paletteIndex(), organizer.status() == OrganizerStatus.CLOSED,
                staffOf(organizerId), eventsOf(events, false), eventsOf(events, true));
    }

    private List<Staff> staffOf(long organizerId) {
        return staffRepository.findByOrganizerId(organizerId).activeMemberships().stream()
                .sorted(Comparator.comparing(StaffMembership::role).thenComparing(StaffMembership::startedAt))
                .map(membership -> new Staff(membership.staffAccountId(),
                        staffAccountRepository.findById(membership.staffAccountId()).orElseThrow().nickname().value(), membership.role()))
                .toList();
    }

    private List<PageEvent> eventsOf(List<OrganizerPageEvent> events, boolean past) {
        return events.stream().filter(event -> event.past() == past)
                .map(event -> new PageEvent(event.publicAddress(), event.title(),
                        event.poster() == null ? null : posterStorage.publicUrlOf(event.poster()), event.firstDate(), event.lastDate(),
                        event.venueName()))
                .toList();
    }
}
