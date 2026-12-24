package com.ticketon.application.event.service;

import com.ticketon.application.account.port.out.StaffAccountRepository;
import com.ticketon.application.event.port.out.EventRepository;
import com.ticketon.application.event.port.out.EventScheduleRepository;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionQuery;
import com.ticketon.application.organizer.port.in.CheckStaffPermissionUseCase;
import com.ticketon.application.organizer.port.in.StaffPermissionResult;
import com.ticketon.application.organizer.port.out.OrganizerRepository;
import com.ticketon.application.organizer.port.out.OrganizerSuspensionRepository;
import com.ticketon.application.organizer.service.StaffAccountLocks;
import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventErrorCode;
import com.ticketon.domain.event.EventSchedule;
import com.ticketon.domain.organizer.OrganizerErrorCode;
import java.time.Clock;

/**
 * 행사를 만들거나 고치는 흐름(행사 만들기 · 복제, 위저드 단계 저장, 포스터 올리기, 일정 편집, 구역 · 입구 추가 · 수정 · 삭제, 배치도 편집,
 * 위저드 4단계의 조기예매 · 쿠폰 · 묶음권 저장)의 시작 — 이 흐름들이 같은 잠금 순서와 같은 재확인을 쓰게 한곳에 둔다. 4단계 저장은 가격(pricing
 * ②)의 서비스라 이 클래스를 공개해 함께 쓴다(위 층이 아래 층을 부른다). 잠금 순서는 운영진 계정 줄 → 주최자 줄 → 행사 줄 → 일정 · 도면 · 입구 ·
 * 가격 줄이다
 * (organizer 서비스의 {@link StaffAccountLocks} 표).
 * <ol>
 *   <li>권한을 확인한다 — 권한이 없는 요청은 아무 줄도 잠그지 않고 막는다.</li>
 *   <li>조작하는 사람의 계정 줄에 외래 키 확인 잠금(FOR KEY SHARE)을 건다 — 조작 기록이 그 줄을 가리킨다. 그 사람의 소속을 바꾸는 흐름(내보내기,
 *       나가기, 소유자 넘기기 등 — 계정 줄 FOR UPDATE)이 먼저 잡았으면 그 흐름이 끝날 때까지 기다린다.</li>
 *   <li>주최자 줄에 외래 키 확인 잠금을 건다 — 새 행사 줄과 조작 기록이 그 줄을 가리킨다. 행사 줄을 잡기 전에 걸어, 행사 줄을 쥔 채 주최자 줄을
 *       기다리지 않는다. 주최자 줄을 FOR UPDATE로 고치는 흐름(공개 정보 편집 · 주최자명 변경 등)이 먼저 잡았으면 그 흐름이 끝날 때까지 기다린다.
 *       외래 키 확인 잠금끼리는 부딪히지 않아 같은 주최자의 다른 행사를 고치는 흐름은 막지 않는다.</li>
 *   <li><b>잠근 뒤 명단을 다시 읽어 권한을 다시 확인한다</b> — 기다리는 사이 그 사람이 내보내졌거나 나갔으면 처음 확인과 같은 규칙(403)으로 막아,
 *       소속이 끝난 뒤의 조작이 처리 · 기록되지 않는다. 두 줄을 쥔 동안에는 그 사람의 소속이 바뀌지 않는다.</li>
 *   <li>(고칠 때) 행사 줄을 FOR UPDATE로 잠그고 읽는다 — 같은 행사의 단계 저장 · 포스터 올리기 · 일정 · 구역 · 입구 저장끼리 차례로 처리된다.
 *       다른 주최자의 행사는 없는 것으로 다룬다. 이때 지금 시각을 상태에 반영해, 수정 범위를 늘 지금 상태로 판정한다. 일정 · 도면과 입구 목록은 행사 줄을 잡은 뒤에 읽고 고친다 — 그 줄들은 따로 잠그지 않는다.</li>
 *   <li>(복제할 때) 원본 행사 줄에 외래 키 확인 잠금(FOR KEY SHARE)을 걸고 읽는다 — 원본은 고치지 않으므로 원본의 편집만 막고, 그 뒤 원본의 도면 ·
 *       입구 목록을 읽는다. 다른 주최자의 행사는 없는 것으로 다룬다.</li>
 * </ol>
 */
public final class EventEditingLocks {

    private EventEditingLocks() {
    }

    /**
     * 권한 확인 → 계정 줄(KEY SHARE) → 주최자 줄(KEY SHARE) → 권한 다시 확인.
     *
     * @return 잠근 뒤 다시 확인한 권한 — 조작 기록에 이 권한(그때의 역할)을 남긴다
     * @throws com.ticketon.domain.error.PermissionDeniedException 처음 확인이나 잠근 뒤의 다시 확인에서 막히면
     */
    public static StaffPermissionResult lockOrganizer(CheckStaffPermissionUseCase checkStaffPermissionUseCase,
            StaffAccountRepository staffAccountRepository, OrganizerRepository organizerRepository,
            CheckStaffPermissionQuery query) {
        StaffPermissionResult checked = checkStaffPermissionUseCase.check(query);
        long staffAccountId = checked.staffAccountId();
        long organizerId = checked.organizerId();
        if (StaffAccountLocks.lockForReferenceInIdOrder(staffAccountRepository, staffAccountId).get(staffAccountId) == null) {
            throw new IllegalStateException("권한을 확인한 운영진 계정이 없습니다: " + staffAccountId);
        }
        organizerRepository.findByIdForKeyShare(organizerId)
                .orElseThrow(() -> new IllegalStateException("권한을 확인한 주최자가 없습니다: " + organizerId));
        return checkStaffPermissionUseCase.check(query);
    }

    /**
     * 정지 중이면 새 행사를 만들지 못한다(docs/01 "정지 4단계"). 정지는 주최자 줄을 잠그고 걸므로 {@link #lockOrganizer} 다음에 부른다.
     *
     * @throws RuleViolationException {@link OrganizerErrorCode#ORGANIZER_SUSPENDED}
     */
    static void requireNewEventAllowed(OrganizerSuspensionRepository suspensionRepository, StaffPermissionResult permission) {
        if (suspensionRepository.findActive(permission.organizerId()).isPresent()) {
            throw new RuleViolationException(OrganizerErrorCode.ORGANIZER_SUSPENDED, "주최자 " + permission.organizerId());
        }
    }

    /**
     * 그 주최자의 행사 줄을 FOR UPDATE로 잠그고 읽는다 — {@link #lockOrganizer} 다음에 부른다. 줄을 잡은 뒤의 시각을 읽어, 저장된 상태가 그보다 뒤처졌으면 앞으로 옮겨
     * 저장한 뒤 돌려준다 — 상태 전환 작업은 분마다 돌아서, 그 사이에 판매가 끝난 행사의 제목을 고치는 일이 생기지 않게 한다.
     *
     * @throws NotFoundException 없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     */
    public static Event lockEvent(EventRepository eventRepository, EventScheduleRepository scheduleRepository,
            StaffPermissionResult permission, long eventId, Clock clock) {
        Event event = eventRepository.findByIdForUpdate(eventId)
                .filter(found -> permission.covers(found.organizerId()))
                .orElseThrow(() -> eventNotFound(permission, eventId));
        if (event.status().movesWithTime() && event.advanceByTime(startedScheduleOf(scheduleRepository, eventId), clock.instant())) {
            eventRepository.save(event);
        }
        return event;
    }

    private static EventSchedule startedScheduleOf(EventScheduleRepository scheduleRepository, long eventId) {
        return scheduleRepository.findByEventId(eventId)
                .orElseThrow(() -> new IllegalStateException("판매를 시작한 행사에 일정이 없습니다: 행사 " + eventId));
    }

    /**
     * 그 주최자의 행사 줄에 외래 키 확인 잠금(FOR KEY SHARE)을 걸고 읽는다 — {@link #lockOrganizer} 다음에 부른다. 그 행사를 고치지 않고 딸린 줄(도면 ·
     * 입구 목록)까지 읽는 흐름(행사 복제)이 쓴다. 그 행사의 편집(행사 줄 FOR UPDATE)만 막아, 읽는 동안 편집이 커밋되지 않는다.
     *
     * @throws NotFoundException 없거나 지운 행사, 다른 주최자의 행사면({@link EventErrorCode#EVENT_NOT_FOUND})
     */
    static Event keyShareEvent(EventRepository eventRepository, StaffPermissionResult permission, long eventId) {
        return eventRepository.findByIdForKeyShare(eventId)
                .filter(event -> permission.covers(event.organizerId()))
                .orElseThrow(() -> eventNotFound(permission, eventId));
    }

    private static NotFoundException eventNotFound(StaffPermissionResult permission, long eventId) {
        return new NotFoundException(EventErrorCode.EVENT_NOT_FOUND, "행사 " + eventId + ", 주최자 " + permission.organizerId());
    }
}
