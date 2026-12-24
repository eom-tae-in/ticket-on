package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.admin.port.in.OrganizerInformationReviewResult;
import com.ticketon.application.admin.port.in.ProvideOrganizerInformationUseCase;
import com.ticketon.application.admin.port.out.OrganizerContactQueryPort;
import com.ticketon.application.admin.query.OrganizerContact;
import com.ticketon.application.booking.port.in.BookingForAdminResult;
import com.ticketon.application.booking.port.in.ManageBookingByAdminUseCase;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerInformationRequestRepository;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.BusinessStatus;
import com.ticketon.domain.organizer.InformationProvisionGround;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.OrganizerInformationRequest;
import com.ticketon.domain.organizer.OrganizerType;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProvideOrganizerInformationService implements ProvideOrganizerInformationUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerInformationRequestRepository requestRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerContactQueryPort contactQueryPort;
    private final EventRepository eventRepository;
    private final ManageBookingByAdminUseCase manageBookingByAdminUseCase;
    private final AudienceAccountRepository audienceAccountRepository;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    ProvideOrganizerInformationService(AdminAccountRepository adminAccountRepository, OrganizerInformationRequestRepository requestRepository,
            OrganizerRepository organizerRepository, OrganizerContactQueryPort contactQueryPort, EventRepository eventRepository,
            ManageBookingByAdminUseCase manageBookingByAdminUseCase, AudienceAccountRepository audienceAccountRepository,
            AdminOperationRecorder operationRecorder, SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.requestRepository = requestRepository;
        this.organizerRepository = organizerRepository;
        this.contactQueryPort = contactQueryPort;
        this.eventRepository = eventRepository;
        this.manageBookingByAdminUseCase = manageBookingByAdminUseCase;
        this.audienceAccountRepository = audienceAccountRepository;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public long register(AccountRef admin, long bookingId, String requester, String caseNumber) {
        AccountRef permitted = permitted(admin);
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(bookingId);
        long organizerId = eventRepository.findById(booking.eventId()).orElseThrow().organizerId();
        BusinessStatus businessStatus = organizerRepository.findBusinessDetails(organizerId).flatMap(details -> details.businessInformation())
                .isPresent() ? BusinessStatus.BUSINESS : BusinessStatus.NON_BUSINESS;
        OrganizerInformationRequest registered = OrganizerInformationRequest.register(organizerId, businessStatus, bookingId, requester, caseNumber,
                clock.instant());
        requireRecipient(booking);
        OrganizerInformationRequest request = requestRepository.add(registered);
        operationRecorder.record(AdminOperationRecord.informationRequestRegistered(permitted, request));
        return request.id().orElseThrow();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OrganizerInformationReviewResult review(AccountRef admin, long requestId) {
        permitted(admin);
        OrganizerInformationRequest request = requestRepository.findById(requestId).orElseThrow(() -> notFound(requestId));
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(request.bookingId());
        return new OrganizerInformationReviewResult(request, nameOf(request.organizerId()), booking.eventTitle(), booking.bookingNumber(),
                emailOf(booking).orElse(null), contactQueryPort.read(request.organizerId()));
    }

    @Override
    @Transactional
    public void provide(AccountRef admin, long requestId, InformationProvisionGround ground) {
        AccountRef permitted = permitted(admin);
        OrganizerInformationRequest request = lock(requestId);
        request.provide(ground, clock.instant());
        requestRepository.update(request);
        BookingForAdminResult booking = manageBookingByAdminUseCase.read(request.bookingId());
        requireRecipient(booking);
        OrganizerContact contact = contactQueryPort.read(request.organizerId());
        operationRecorder.record(AdminOperationRecord.organizerInformationProvided(permitted, request, booking.bookingNumber()));
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.audience(booking.audienceAccountId()),
                NotificationKind.ORGANIZER_INFORMATION_PROVIDED, new NotificationContent("'%s' 주최자 정보를 알려 드립니다".formatted(booking.eventTitle()), """
                        '%s' 예매와 관련한 분쟁을 해결하실 수 있도록 주최자 정보를 알려 드립니다.
                        제공 근거: %s (%s)

                        %s: %s
                        연락처: %s

                        이 정보는 분쟁을 해결하는 데에만 써 주세요.
                        """.formatted(booking.eventTitle(), ground.label(), request.source(),
                        contact.type() == OrganizerType.INDIVIDUAL ? "이름" : "단체명", contact.name(), contact.phoneNumber()))));
    }

    @Override
    @Transactional
    public void reject(AccountRef admin, long requestId, String reason) {
        AccountRef permitted = permitted(admin);
        OrganizerInformationRequest request = lock(requestId);
        request.reject(reason, clock.instant());
        requestRepository.update(request);
        operationRecorder.record(AdminOperationRecord.informationRequestRejected(permitted, request));
    }

    private void requireRecipient(BookingForAdminResult booking) {
        if (emailOf(booking).isEmpty()) {
            throw new RuleViolationException(OrganizerErrorCode.INFORMATION_RECIPIENT_WITHDRAWN, "관객 " + booking.audienceAccountId());
        }
    }

    private Optional<String> emailOf(BookingForAdminResult booking) {
        return audienceAccountRepository.findById(booking.audienceAccountId())
                .filter(account -> account.status() != AudienceAccountStatus.WITHDRAWN)
                .map(account -> account.personalInformation().email().value());
    }

    private String nameOf(long organizerId) {
        return organizerRepository.findById(organizerId).orElseThrow().name().value();
    }

    private OrganizerInformationRequest lock(long requestId) {
        return requestRepository.findByIdForUpdate(requestId).orElseThrow(() -> notFound(requestId));
    }

    private static NotFoundException notFound(long requestId) {
        return new NotFoundException(OrganizerErrorCode.INFORMATION_REQUEST_NOT_FOUND, "요청 " + requestId);
    }

    private AccountRef permitted(AccountRef admin) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(AdminAction.PROVIDE_NON_BUSINESS_ORGANIZER_INFORMATION);
        return account.accountRef();
    }
}
