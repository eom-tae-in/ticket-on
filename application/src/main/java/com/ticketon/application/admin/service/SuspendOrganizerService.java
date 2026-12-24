package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.admin.port.in.OrganizerSuspensionResult;
import com.ticketon.application.admin.port.in.OrganizerSuspensionResult.Operator;
import com.ticketon.application.admin.port.in.SuspendOrganizerCommand;
import com.ticketon.application.admin.port.in.SuspendOrganizerUseCase;
import com.ticketon.application.admin.port.out.OrganizerEventQueryPort;
import com.ticketon.application.admin.query.OrganizerEventToSuspend;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.in.CancelEventByAdminUseCase;
import com.ticketon.application.notification.port.in.SendNotificationCommand;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OrganizerStaffRepository;
import com.ticketon.application.organizer.port.out.OrganizerSuspensionRepository;
import com.ticketon.application.organizer.port.out.StaffBlockRepository;
import com.ticketon.application.organizer.service.StaffAccountLocks;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.StaffAccount;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.ConflictException;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.event.SalesPauseCause;
import com.ticketon.domain.notification.NotificationContent;
import com.ticketon.domain.notification.NotificationKind;
import com.ticketon.domain.notification.NotificationRecipient;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import com.ticketon.domain.organizer.OrganizerStaff;
import com.ticketon.domain.organizer.OrganizerSuspension;
import com.ticketon.domain.organizer.StaffBlock;
import com.ticketon.domain.organizer.StaffMembership;
import com.ticketon.domain.organizer.StaffRole;
import com.ticketon.domain.organizer.SuspensionStage;
import java.text.Normalizer;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주최자 정지. <b>잠금 순서</b> — (4단계) 운영진 계정 줄(id 순) → 주최자 줄(FOR UPDATE) → 행사 줄(id 순). 주최자 줄을 잠그므로 새 행사 만들기와 판매
 * 시작은 정지가 끝날 때까지 기다렸다가 막힌다.
 */
@Service
public class SuspendOrganizerService implements SuspendOrganizerUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerStaffRepository staffRepository;
    private final OrganizerSuspensionRepository suspensionRepository;
    private final StaffBlockRepository blockRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerEventQueryPort eventQueryPort;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final CancelEventByAdminUseCase cancelEventByAdminUseCase;
    private final EventReportCloser reportCloser;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final Clock clock;

    SuspendOrganizerService(AdminAccountRepository adminAccountRepository, OrganizerRepository organizerRepository,
            OrganizerStaffRepository staffRepository, OrganizerSuspensionRepository suspensionRepository, StaffBlockRepository blockRepository,
            StaffAccountRepository staffAccountRepository, OrganizerEventQueryPort eventQueryPort, EventRepository eventRepository,
            EventScheduleRepository scheduleRepository, CancelEventByAdminUseCase cancelEventByAdminUseCase, EventReportCloser reportCloser,
            AdminOperationRecorder operationRecorder, SendNotificationUseCase sendNotificationUseCase, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.organizerRepository = organizerRepository;
        this.staffRepository = staffRepository;
        this.suspensionRepository = suspensionRepository;
        this.blockRepository = blockRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.eventQueryPort = eventQueryPort;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.cancelEventByAdminUseCase = cancelEventByAdminUseCase;
        this.reportCloser = reportCloser;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public OrganizerSuspensionResult get(AccountRef admin, long organizerId) {
        permitted(admin, AdminAction.SUSPEND_ORGANIZER);
        Organizer organizer = organizerRepository.findById(organizerId).orElseThrow(() -> notFound(organizerId));
        return new OrganizerSuspensionResult(organizerId, organizer.name().value(),
                suspensionRepository.findByOrganizerId(organizerId).reversed(),
                eventQueryPort.findToSuspend(organizerId).stream().map(event -> new OrganizerSuspensionResult.Event(event,
                        cancelEventByAdminUseCase.countBookers(event.eventId(), false),
                        cancelEventByAdminUseCase.countBookers(event.eventId(), true))).toList(),
                staffRepository.findByOrganizerId(organizerId).activeMemberships().stream()
                        .filter(membership -> membership.role() == StaffRole.OPERATOR).map(this::operatorOf).toList());
    }

    private Operator operatorOf(StaffMembership membership) {
        StaffAccount account = staffAccountRepository.findById(membership.staffAccountId()).orElseThrow();
        return new Operator(membership.staffAccountId(), account.nickname().value(), account.personalInformation().email().value());
    }

    @Override
    @Transactional
    public void suspend(SuspendOrganizerCommand command) {
        boolean permanent = command.stage() == SuspensionStage.PERMANENT;
        AccountRef admin = permitted(command.admin(), permanent ? AdminAction.PERMANENTLY_SUSPEND_ORGANIZER : AdminAction.SUSPEND_ORGANIZER);
        long organizerId = command.organizerId();
        Map<Long, StaffAccount> lockedStaff = permanent ? lockStaff(organizerId) : Map.of();
        Organizer organizer = organizerRepository.findByIdForUpdate(organizerId).orElseThrow(() -> notFound(organizerId));
        Instant now = clock.instant();
        if (!organizer.isActive()) {
            throw new RuleViolationException(OrganizerErrorCode.ORGANIZER_NOT_ACTIVE, "주최자 " + organizerId);
        }
        requireTypedName(command, organizer);
        List<OrganizerEventToSuspend> events = eventsOf(command);

        replaceSuspension(command, now);
        sendNotificationUseCase.send(noticeOf(command, organizer, events));
        for (OrganizerEventToSuspend event : events) {
            if (command.stage() == SuspensionStage.SALES_STOPPED) {
                holdSales(event.eventId(), admin, now);
            } else {
                cancelEventByAdminUseCase.cancel(event.eventId(), command.includingPast());
            }
            reportCloser.close(event.eventId(), event.title(), EventReportStatus.ACTION_TAKEN, now);
        }
        if (permanent) {
            close(command, organizer, lockedStaff, now);
        }
        operationRecorder.record(AdminOperationRecord.organizerSuspended(admin, organizerId, organizer.name(), command.stage(), events.size(),
                command.reason(), now));
    }

    private void replaceSuspension(SuspendOrganizerCommand command, Instant now) {
        Optional<OrganizerSuspension> current = suspensionRepository.findActive(command.organizerId());
        OrganizerSuspension suspension = OrganizerSuspension.suspend(command.organizerId(), command.stage(), command.reason(), current, now);
        current.ifPresent(suspensionRepository::saveEnd);
        suspensionRepository.add(suspension);
    }

    /** 대상 행사 — id 순서. 1단계는 없고, 4단계는 모두다. */
    private List<OrganizerEventToSuspend> eventsOf(SuspendOrganizerCommand command) {
        if (command.stage() == SuspensionStage.NEW_EVENTS_BLOCKED) {
            return List.of();
        }
        List<OrganizerEventToSuspend> events = eventQueryPort.findToSuspend(command.organizerId()).stream()
                .filter(event -> command.stage() == SuspensionStage.PERMANENT || command.eventIds().contains(event.eventId()))
                .sorted(Comparator.comparingLong(OrganizerEventToSuspend::eventId)).toList();
        if (command.stage() != SuspensionStage.PERMANENT && (events.isEmpty() || events.size() != command.eventIds().size())) {
            throw new RuleViolationException(OrganizerErrorCode.SUSPENSION_EVENT_INVALID,
                    "주최자 " + command.organizerId() + ", 고른 행사 " + command.eventIds());
        }
        return events;
    }

    /** 되돌릴 수 없는 단계는 주최자명을 적어 확인한다. */
    private static void requireTypedName(SuspendOrganizerCommand command, Organizer organizer) {
        if (command.stage().compareTo(SuspensionStage.FULL_REFUND) < 0) {
            return;
        }
        String typed = command.organizerName() == null ? "" : Normalizer.normalize(command.organizerName().strip(), Normalizer.Form.NFC);
        if (!typed.equals(organizer.name().value())) {
            throw new RuleViolationException(OrganizerErrorCode.ORGANIZER_NAME_MISMATCH, "주최자 " + command.organizerId());
        }
    }

    private void holdSales(long eventId, AccountRef admin, Instant now) {
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow();
        event.holdSales(SalesPauseCause.ADMIN_SUSPENSION, admin.id(), scheduleRepository.findByEventId(eventId).orElseThrow(), now);
        eventRepository.save(event);
    }

    private Map<Long, StaffAccount> lockStaff(long organizerId) {
        return StaffAccountLocks.lockInIdOrder(staffAccountRepository, staffRepository.findByOrganizerId(organizerId).activeMemberships().stream()
                .mapToLong(StaffMembership::staffAccountId).toArray());
    }

    /** 주최자를 닫고 운영진 전원을 빼고, 소유자와 가담한 운영자를 차단한다. */
    private void close(SuspendOrganizerCommand command, Organizer organizer, Map<Long, StaffAccount> lockedStaff, Instant now) {
        organizer.suspendPermanently();
        organizerRepository.savePermanentSuspension(organizer);
        OrganizerStaff staff = staffRepository.findByOrganizerId(command.organizerId());
        for (StaffMembership ended : staff.endAll(now)) {
            StaffAccount account = lockedStaff.get(ended.staffAccountId());
            if (account == null) {
                throw new ConflictException(OrganizerErrorCode.STAFF_CHANGED_WHILE_SUSPENDING, "운영진 " + ended.staffAccountId());
            }
            staffRepository.saveEnded(ended);
            if (ended.role() == StaffRole.OWNER || command.accompliceStaffIds().contains(ended.staffAccountId())) {
                blockRepository.add(StaffBlock.block(ended, account.personalInformation().name(), account.personalInformation().email(), now));
            }
        }
    }

    @Override
    @Transactional
    public void lift(AccountRef admin, long organizerId) {
        AccountRef permitted = permitted(admin, AdminAction.SUSPEND_ORGANIZER);
        Organizer organizer = organizerRepository.findByIdForUpdate(organizerId).orElseThrow(() -> notFound(organizerId));
        Instant now = clock.instant();
        OrganizerSuspension suspension = suspensionRepository.findActive(organizerId)
                .orElseThrow(() -> new RuleViolationException(OrganizerErrorCode.ORGANIZER_NOT_SUSPENDED, "주최자 " + organizerId));
        suspension.lift(now);
        suspensionRepository.saveEnd(suspension);
        List<String> resumable = eventQueryPort.findHeldBySuspension(organizerId).stream().map(eventId -> release(eventId, now))
                .flatMap(Optional::stream).toList();
        operationRecorder.record(AdminOperationRecord.organizerSuspensionLifted(permitted, organizerId, organizer.name(), now));
        sendNotificationUseCase.send(new SendNotificationCommand(NotificationRecipient.organizer(organizerId),
                NotificationKind.ORGANIZER_SUSPENSION_LIFTED, new NotificationContent("'%s' 정지가 해제되었습니다".formatted(organizer.name().value()),
                        "'%s'의 정지가 해제되었습니다. 새 행사를 만들고 판매를 시작하실 수 있습니다.\n".formatted(organizer.name().value())
                                + (resumable.isEmpty() ? "" : "\n멈춘 판매는 저절로 열리지 않습니다. 판매를 재개할 수 있습니다: %s\n".formatted(
                                        String.join(", ", resumable))))));
    }

    /** @return 주최자가 이제 재개할 수 있는 행사면 그 이름. 페이지가 내려가 있거나 판매가 끝났으면 비어 있다 */
    private Optional<String> release(long eventId, Instant now) {
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow();
        event.advanceByTime(scheduleRepository.findByEventId(eventId).orElseThrow(), now);
        event.releaseSalesHold(SalesPauseCause.ADMIN_SUSPENSION, now);
        eventRepository.save(event);
        return event.status() == EventStatus.SALES_PAUSED && event.activeSalesHolds().isEmpty()
                ? Optional.of(event.basicInformation().title().value()) : Optional.empty();
    }

    private AccountRef permitted(AccountRef admin, AdminAction action) {
        AdminAccount account = ReviewingAdmin.of(adminAccountRepository, admin);
        account.requirePermission(action);
        return account.accountRef();
    }

    private static NotFoundException notFound(long organizerId) {
        return new NotFoundException(OrganizerErrorCode.ORGANIZER_NOT_FOUND, "주최자 " + organizerId);
    }

    private static SendNotificationCommand noticeOf(SuspendOrganizerCommand command, Organizer organizer, List<OrganizerEventToSuspend> events) {
        String titles = String.join(", ", events.stream().map(OrganizerEventToSuspend::title).toList());
        String effect = switch (command.stage()) {
            case NEW_EVENTS_BLOCKED -> "새 행사를 만들거나 작성 중인 행사의 판매를 시작할 수 없습니다. 이미 판매 중인 행사는 그대로입니다.";
            case SALES_STOPPED -> "새 행사를 만들거나 판매를 시작할 수 없고, 다음 행사의 판매를 멈췄습니다: %s\n기존 예매는 그대로 유효합니다.".formatted(titles);
            case FULL_REFUND -> "새 행사를 만들거나 판매를 시작할 수 없고, 다음 행사를 취소하고 예매자 전원에게 환불과 배상을 했습니다: %s".formatted(titles);
            case PERMANENT -> "주최자를 닫았습니다. 남은 행사를 모두 취소하고 예매자 전원에게 환불과 배상을 했습니다. 정산 대기금은 보류합니다.";
        };
        return new SendNotificationCommand(NotificationRecipient.organizer(command.organizerId()), NotificationKind.ORGANIZER_SUSPENDED,
                new NotificationContent("'%s' %s 안내".formatted(organizer.name().value(),
                        command.stage() == SuspensionStage.PERMANENT ? "영구 정지" : "정지"), """
                        '%s'에 정지 %d단계(%s) 조치를 했습니다.
                        사유: %s

                        %s
                        이의가 있으면 문의해 주세요.
                        """.formatted(organizer.name().value(), command.stage().number(), command.stage().label(), command.reason().strip(), effect)));
    }
}
