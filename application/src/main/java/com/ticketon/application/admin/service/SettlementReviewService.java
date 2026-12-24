package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AdminAccountRepository;
import com.ticketon.application.admin.port.in.CompleteSettlementCommand;
import com.ticketon.application.admin.port.in.CompleteSettlementUseCase;
import com.ticketon.application.admin.port.in.GetSettlementsUseCase;
import com.ticketon.application.admin.port.in.SettlementReviewResult;
import com.ticketon.application.admin.port.in.SettlementToCompleteResult;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.eventchange.port.out.OrganizerCancellationRepository;
import com.ticketon.application.notification.port.in.SendNotificationUseCase;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.settlement.port.out.OrganizerReceivableRepository;
import com.ticketon.application.settlement.port.out.SettlementQueryPort;
import com.ticketon.application.settlement.port.out.SettlementRepository;
import com.ticketon.application.settlement.query.ClosedEvent;
import com.ticketon.common.BusinessDayCalculator;
import com.ticketon.common.KoreanTime;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAccount;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventStatus;
import com.ticketon.domain.organizer.Organizer;
import com.ticketon.domain.organizer.OrganizerBusinessDetails;
import com.ticketon.domain.organizer.OrganizerStatus;
import com.ticketon.domain.organizer.SettlementAccount;
import com.ticketon.domain.pricing.Money;
import com.ticketon.domain.settlement.OrganizerReceivable;
import com.ticketon.domain.settlement.Settlement;
import com.ticketon.domain.settlement.SettlementAmounts;
import com.ticketon.domain.settlement.SettlementDeadline;
import com.ticketon.domain.settlement.SettlementErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 — 정산 완료 처리. 주최자 줄, 행사 줄 순서로 잠근다. 주최자 줄을 잠가 같은 주최자의 두 정산이 한 미수금을 함께 빼지 않고, 그 사이 정산 계좌도
 * 바뀌지 않는다. 행사 줄을 잠가 지연 환급 · 공연 중단 처리와 겹치지 않는다.
 */
@Service
public class SettlementReviewService implements GetSettlementsUseCase, CompleteSettlementUseCase {

    private final AdminAccountRepository adminAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final OrganizerCancellationRepository cancellationRepository;
    private final SettlementQueryPort settlementQueryPort;
    private final SettlementRepository settlementRepository;
    private final OrganizerReceivableRepository receivableRepository;
    private final AdminOperationRecorder operationRecorder;
    private final SendNotificationUseCase sendNotificationUseCase;
    private final BusinessDayCalculator businessDayCalculator;
    private final Clock clock;

    SettlementReviewService(AdminAccountRepository adminAccountRepository, OrganizerRepository organizerRepository,
            EventRepository eventRepository, EventScheduleRepository scheduleRepository, OrganizerCancellationRepository cancellationRepository,
            SettlementQueryPort settlementQueryPort, SettlementRepository settlementRepository,
            OrganizerReceivableRepository receivableRepository, AdminOperationRecorder operationRecorder,
            SendNotificationUseCase sendNotificationUseCase, BusinessDayCalculator businessDayCalculator, Clock clock) {
        this.adminAccountRepository = adminAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.cancellationRepository = cancellationRepository;
        this.settlementQueryPort = settlementQueryPort;
        this.settlementRepository = settlementRepository;
        this.receivableRepository = receivableRepository;
        this.operationRecorder = operationRecorder;
        this.sendNotificationUseCase = sendNotificationUseCase;
        this.businessDayCalculator = businessDayCalculator;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<SettlementToCompleteResult> list(AccountRef admin) {
        requireSettlementAdmin(admin);
        LocalDate today = KoreanTime.toDate(clock.instant());
        return settlementQueryPort.findUnsettled().stream().map(event -> {
            SettlementDeadline deadline = SettlementDeadline.of(event.endedOn(), businessDayCalculator);
            return new SettlementToCompleteResult(event, deadline.dueDate(), deadline.isApproaching(today, businessDayCalculator),
                    event.totals().amounts(openReceivableOf(event.organizerId())).balance());
        }).sorted(Comparator.comparing(SettlementToCompleteResult::dueDate)).toList();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public SettlementReviewResult get(AccountRef admin, long eventId) {
        requireSettlementAdmin(admin);
        ClosedEvent event = settlementQueryPort.findClosed(eventId).orElseThrow(() -> eventNotFound(eventId));
        LocalDate dueDate = SettlementDeadline.of(event.endedOn(), businessDayCalculator).dueDate();
        return settlementRepository.findByEventId(eventId)
                .map(done -> new SettlementReviewResult(event, dueDate, done.amounts(), done.account(), done.completedAt()))
                .orElseGet(() -> new SettlementReviewResult(event, dueDate, event.totals().amounts(openReceivableOf(event.organizerId())),
                        accountOf(event.organizerId()).orElse(null), null));
    }

    @Override
    @Transactional
    public void complete(CompleteSettlementCommand command) {
        AdminAccount admin = requireSettlementAdmin(command.admin());
        long eventId = command.eventId();
        long organizerId = eventRepository.findById(eventId).orElseThrow(() -> eventNotFound(eventId)).organizerId();
        Organizer organizer = organizerRepository.findByIdForUpdate(organizerId).orElseThrow();
        Event event = eventRepository.findByIdForUpdate(eventId).orElseThrow(() -> eventNotFound(eventId));
        if (event.status() == EventStatus.SETTLED) {
            throw new RuleViolationException(SettlementErrorCode.SETTLEMENT_ALREADY_COMPLETED, "행사 " + eventId);
        }
        if (organizer.status() == OrganizerStatus.PERMANENTLY_SUSPENDED) {
            throw new RuleViolationException(SettlementErrorCode.SETTLEMENT_HELD, "주최자 " + organizerId);
        }
        Instant now = clock.instant();
        event.completeSettlement(scheduleRepository.findByEventId(eventId).orElseThrow(), now);
        SettlementAccount account = accountOf(organizerId)
                .orElseThrow(() -> new RuleViolationException(SettlementErrorCode.SETTLEMENT_ACCOUNT_MISSING, "주최자 " + organizerId));
        // 배상을 정했는지 먼저 읽는다. 금액을 먼저 읽으면 그 사이에 정해진 배상이 빠질 수 있다.
        boolean compensationUndecided = cancellationRepository.existsAwaitingDecision(eventId);
        List<OrganizerReceivable> openReceivables = receivableRepository.findOpenByOrganizerId(organizerId);
        SettlementAmounts amounts = settlementQueryPort.totalsOf(eventId).amounts(OrganizerReceivable.totalOf(openReceivables));
        Settlement.Completion completion = Settlement.complete(eventId, organizerId, amounts, account, openReceivables, compensationUndecided,
                now);
        long balance = amounts.balance().won();
        if (balance != command.seenBalance() || !account.accountNumber().equals(command.accountNumber())) {
            throw new RuleViolationException(SettlementErrorCode.SETTLEMENT_CHANGED, "행사 " + eventId);
        }

        eventRepository.save(event);
        settlementRepository.add(completion.settlement());
        openReceivables.forEach(receivableRepository::saveClosed);
        completion.newReceivable().ifPresent(receivableRepository::add);
        String title = event.basicInformation().title().value();
        operationRecorder.record(AdminOperationRecord.settlementCompleted(admin.accountRef(), eventId,
                organizer.name().value() + " · " + title, balance, now));
        sendNotificationUseCase.send(SettlementCompletedNotice.of(title, completion.settlement()));
    }

    private AdminAccount requireSettlementAdmin(AccountRef account) {
        AdminAccount admin = ReviewingAdmin.of(adminAccountRepository, account);
        admin.requirePermission(AdminAction.COMPLETE_SETTLEMENT);
        return admin;
    }

    private Money openReceivableOf(long organizerId) {
        return OrganizerReceivable.totalOf(receivableRepository.findOpenByOrganizerId(organizerId));
    }

    private Optional<SettlementAccount> accountOf(long organizerId) {
        return organizerRepository.findBusinessDetails(organizerId).map(OrganizerBusinessDetails::settlementAccount);
    }

    private static NotFoundException eventNotFound(long eventId) {
        return new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId);
    }
}
