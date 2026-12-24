package com.ticketon.application.admin.service;

import com.ticketon.application.account.port.out.AudienceAccountRepository;
import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.admin.port.in.EventReportsReviewResult;
import com.ticketon.application.admin.port.in.EventReportsReviewResult.PerformerNotice;
import com.ticketon.application.admin.port.in.EventReportsReviewResult.Report;
import com.ticketon.application.admin.port.in.EventReportsReviewResult.Session;
import com.ticketon.application.admin.port.in.HandleEventReportsUseCase;
import com.ticketon.application.admin.service.AdminEventEditing.Target;
import com.ticketon.application.event.port.out.EventChangeHistoryQueryPort;
import com.ticketon.application.event.port.out.EventPageTakedownRepository;
import com.ticketon.application.event.port.out.EventReportRepository;
import com.ticketon.application.event.port.out.PerformerChangeRepository;
import com.ticketon.application.event.query.EventChangeHistoryEntry;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OrganizerStaffRepository;
import com.ticketon.domain.account.AccountRef;
import com.ticketon.domain.account.AdminAction;
import com.ticketon.domain.account.AudienceAccountStatus;
import com.ticketon.domain.admin.AdminOperationRecord;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.event.EventCorrectionRequest;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventReport;
import com.ticketon.domain.event.EventReportStatus;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.event.EventSession;
import java.time.LocalTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HandleEventReportsService implements HandleEventReportsUseCase {

    private final AdminEventEditing editing;
    private final EventReportRepository reportRepository;
    private final EventReportCloser reportCloser;
    private final EventPageTakedownRepository takedownRepository;
    private final EventChangeHistoryQueryPort changeHistoryQueryPort;
    private final PerformerChangeRepository performerChangeRepository;
    private final OrganizerRepository organizerRepository;
    private final OrganizerStaffRepository organizerStaffRepository;
    private final StaffAccountRepository staffAccountRepository;
    private final AudienceAccountRepository audienceAccountRepository;
    private final AdminOperationRecorder operationRecorder;

    HandleEventReportsService(AdminEventEditing editing, EventReportRepository reportRepository, EventReportCloser reportCloser,
            EventPageTakedownRepository takedownRepository, EventChangeHistoryQueryPort changeHistoryQueryPort,
            PerformerChangeRepository performerChangeRepository, OrganizerRepository organizerRepository,
            OrganizerStaffRepository organizerStaffRepository, StaffAccountRepository staffAccountRepository,
            AudienceAccountRepository audienceAccountRepository, AdminOperationRecorder operationRecorder) {
        this.editing = editing;
        this.reportRepository = reportRepository;
        this.reportCloser = reportCloser;
        this.takedownRepository = takedownRepository;
        this.changeHistoryQueryPort = changeHistoryQueryPort;
        this.performerChangeRepository = performerChangeRepository;
        this.organizerRepository = organizerRepository;
        this.organizerStaffRepository = organizerStaffRepository;
        this.staffAccountRepository = staffAccountRepository;
        this.audienceAccountRepository = audienceAccountRepository;
        this.operationRecorder = operationRecorder;
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public EventReportsReviewResult get(AccountRef admin, long eventId) {
        Target target = editing.read(admin, AdminAction.HANDLE_EVENT_REPORT, eventId);
        List<EventReport> pending = reportRepository.findPending(eventId);
        if (pending.isEmpty()) {
            throw noReport(eventId);
        }
        EventSchedule schedule = target.schedule().orElseThrow();
        long organizerId = target.event().organizerId();
        return new EventReportsReviewResult(eventId, target.title(), target.event().publicAddress().value(), organizerId,
                organizerRepository.findById(organizerId).orElseThrow().name().value(), ownerEmailOf(organizerId), target.status(),
                EventCorrectionRequest.isPossibleIn(target.status()), takedownRepository.findActive(eventId).isPresent(),
                pending.stream().map(this::reportOf).toList(),
                schedule.sessions().stream().map(session -> sessionOf(schedule, session, target)).toList(),
                changeHistoryQueryPort.findByEventId(eventId).stream().filter(entry -> !isFirstVersion(entry)).toList(),
                performerChangeRepository.findByEvent(eventId).stream()
                        .map(change -> new PerformerNotice(schedule.dateOf(change.sessionId()).date(),
                                startTimeOf(schedule.session(change.sessionId())), change.description(), change.announcedAt()))
                        .toList());
    }

    @Override
    @Transactional
    public void close(AccountRef admin, long eventId, EventReportStatus result) {
        Target target = editing.lock(admin, AdminAction.HANDLE_EVENT_REPORT, eventId);
        int closed = reportCloser.close(eventId, target.title(), result, target.now());
        if (closed == 0) {
            throw noReport(eventId);
        }
        operationRecorder.record(AdminOperationRecord.eventReportsClosed(target.admin(), eventId, target.title() + " · " + closed + "건", result,
                target.now()));
    }

    private static NotFoundException noReport(long eventId) {
        return new NotFoundException(EventErrorCode.EVENT_REPORT_NOT_FOUND, "행사 " + eventId);
    }

    /** 닫힌 주최자는 소유자가 없다. */
    private String ownerEmailOf(long organizerId) {
        return organizerStaffRepository.findByOrganizerId(organizerId).currentOwner().stream().boxed()
                .flatMap(owner -> staffAccountRepository.findById(owner).stream()).map(owner -> owner.personalInformation().email().value()).findFirst().orElse(null);
    }

    private Report reportOf(EventReport report) {
        return new Report(report.reason(), report.content().orElse(null), report.receivedAt(), reporterEmailOf(report.audienceAccountId()));
    }

    /** 탈퇴했으면 null이다. */
    private String reporterEmailOf(long audienceAccountId) {
        return audienceAccountRepository.findById(audienceAccountId)
                .filter(account -> account.status() != AudienceAccountStatus.WITHDRAWN)
                .map(account -> account.personalInformation().email().value()).orElse(null);
    }

    private static Session sessionOf(EventSchedule schedule, EventSession session, Target target) {
        return new Session(session.id().orElseThrow(), schedule.dateOf(session.id().orElseThrow()).date(), startTimeOf(session),
                !target.now().isBefore(schedule.timesOf(session).startsAt()), session.isCancelled());
    }

    private static LocalTime startTimeOf(EventSession session) {
        return session.time().map(time -> time.startTime()).orElse(null);
    }

    /** 판매를 시작하며 쌓인 버전은 바꾼 것이 아니다. */
    private static boolean isFirstVersion(EventChangeHistoryEntry entry) {
        return entry.previousContent() == null && !entry.target().allowsEmptyContent();
    }
}
