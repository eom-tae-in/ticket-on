package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.in.EventWizardResult;
import com.ticketon.application.event.port.in.SaveEventBasicInformationCommand;
import com.ticketon.application.event.port.in.SaveEventBasicInformationUseCase;
import com.ticketon.application.event.port.out.EventCategoryRepository;
import com.ticketon.application.event.port.out.EventPosterStoragePort;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.event.port.out.EventTicketHistoryPort;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.RecordStaffOperationCommand;
import com.ticketon.application.organizer.port.in.RecordStaffOperationUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventBasicInformation;
import com.ticketon.domain.event.EventChangeHistory;
import com.ticketon.domain.event.EventChangeHistoryVersion;
import com.ticketon.domain.event.EventEditScope;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.NoticeableChange;
import com.ticketon.domain.organizer.StaffAction;
import com.ticketon.domain.organizer.StaffOperationTargetKind;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 위저드 1단계(기본 정보) 저장 — 저장하는 규칙(바뀐 항목마다 수정 범위 확인, 같은 값이면 바꾸지 않음, 진행 단계 · 마지막 수정 시각)은
 * {@link Event#saveBasicInformationStep}이 갖고, 여기서는 권한을 확인하고 줄을 잠가 읽은 뒤 카테고리를 고르고, 바뀌었으면 저장하고 조작 기록을
 * 남긴다.
 * <p>
 * <b>한 트랜잭션이다.</b> 권한 확인 → 계정 줄(KEY SHARE) → 주최자 줄(KEY SHARE) → 권한 다시 확인 → 행사 줄(FOR UPDATE) → 저장 → 변경 이력 →
 * 조작 기록({@link EventEditingLocks}). 지금과 같은 값이면(자동 임시저장을 여러 번 해도) 저장도 이력도 기록도 하지 않는다.
 * <p>
 * <b>변경 이력</b> — 판매를 시작한 뒤 제목 · 소개 · 상세 안내 · 지도 링크 · 공개용 연락처가 바뀌면 바꾸기 전 기본 정보와 견줘 칸마다 새 버전을
 * 쌓는다({@link EventChangeHistory#basicInformationVersions}, {@link EventChangeHistoryRecorder}). 작성 중에는 쌓지 않는다. 운영자가 제목을 바꾸면
 * 소유자에게 '운영자가 행사 제목을 바꿈' 메일이 간다 — 소유자 본인이 바꾸면 가지 않는다({@link EventChangeHistory#notifiesOwner}). 같은 행사를 거의 동시에 저장하면 뒤의
 * 저장은 행사 줄에서 앞의 저장을 기다렸다가 바뀐 값을 읽는다 — 같은 값이면 뒤의 저장은 바뀐 것이 없다.
 */
@Service
public class SaveEventBasicInformationService implements SaveEventBasicInformationUseCase {

    static final String OPERATION_SUMMARY = "행사 기본 정보 저장 (1단계)";

    private final CheckStaffPermissionUseCase checkStaffPermissionUseCase;
    private final RecordStaffOperationUseCase recordStaffOperationUseCase;
    private final StaffAccountRepository staffAccountRepository;
    private final OrganizerRepository organizerRepository;
    private final EventRepository eventRepository;
    private final EventScheduleRepository scheduleRepository;
    private final EventCategoryRepository categoryRepository;
    private final EventPosterStoragePort posterStorage;
    private final EventChangeHistoryRecorder historyRecorder;
    private final EventChangeNotices changeNotices;
    private final EventTicketHistoryPort ticketHistoryPort;
    private final Clock clock;

    public SaveEventBasicInformationService(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            RecordStaffOperationUseCase recordStaffOperationUseCase, StaffAccountRepository staffAccountRepository,
            OrganizerRepository organizerRepository, EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            EventCategoryRepository categoryRepository, EventPosterStoragePort posterStorage, EventChangeHistoryRecorder historyRecorder,
            EventChangeNotices changeNotices, EventTicketHistoryPort ticketHistoryPort, Clock clock) {
        this.checkStaffPermissionUseCase = checkStaffPermissionUseCase;
        this.recordStaffOperationUseCase = recordStaffOperationUseCase;
        this.staffAccountRepository = staffAccountRepository;
        this.organizerRepository = organizerRepository;
        this.eventRepository = eventRepository;
        this.scheduleRepository = scheduleRepository;
        this.categoryRepository = categoryRepository;
        this.posterStorage = posterStorage;
        this.historyRecorder = historyRecorder;
        this.changeNotices = changeNotices;
        this.ticketHistoryPort = ticketHistoryPort;
        this.clock = clock;
    }

    @Override
    @Transactional
    public EventWizardResult save(SaveEventBasicInformationCommand command) {
        StaffPermissionResult permission = EventEditingLocks.lockOrganizer(checkStaffPermissionUseCase,
                staffAccountRepository, organizerRepository,
                new CheckStaffPermissionQuery(command.actingStaff(), StaffAction.EDIT_EVENT));
        Event event = EventEditingLocks.lockEvent(eventRepository, scheduleRepository, permission, command.eventId(), clock);
        Instant now = clock.instant();
        EventBasicInformation basicInformation = command.basicInformation().toBasicInformation(categoryRepository.loadCatalog());
        EventBasicInformation before = event.basicInformation();

        requireVenueFreeOfInvitations(event, basicInformation);
        if (event.saveBasicInformationStep(basicInformation, now)) {
            List<EventChangeHistoryVersion> versions = EventChangeHistory.basicInformationVersions(event, before);
            List<NoticeableChange> changes = NoticeableChange.of(versions);
            List<Long> recipients = changeNotices.recipientsOf(command.eventId(), changes, command.changeNotice());
            eventRepository.save(event);
            historyRecorder.record(permission, command.eventId(), versions, !recipients.isEmpty(), now);
            changeNotices.send(event, changes, recipients);
            recordStaffOperationUseCase.record(new RecordStaffOperationCommand(permission, StaffOperationTargetKind.EVENT,
                    command.eventId(), OPERATION_SUMMARY, now));
        }
        return EventWizardResults.of(event, posterStorage);
    }

    /** 예매가 열리기 전이라도 초대권을 받은 사람이 있으면 장소는 승인을 받아 바꾼다(docs/09 "오픈 전에 발권하면 그 초대권이 걸린 것은 잠깁니다"). */
    private void requireVenueFreeOfInvitations(Event event, EventBasicInformation changed) {
        if (event.editScope() == EventEditScope.EVERYTHING_EXCEPT_INVITED && !event.basicInformation().venue().equals(changed.venue())
                && ticketHistoryPort.hasLiveInvitation(event.id().orElseThrow())) {
            throw new RuleViolationException(EventErrorCode.VENUE_CHANGE_NEEDS_ADMIN_APPROVAL, "행사 " + event.id().orElseThrow() + " — 초대권 있음");
        }
    }
}
