package com.ticketon.application.event.port.out;

import com.ticketon.domain.event.Event;
import com.ticketon.domain.event.EventPublicAddress;
import java.time.Instant;
import java.util.Optional;

/**
 * 행사 저장소 — 나가는 포트.
 * <p>
 * 행사 한 줄(기본 정보 · 포스터 열쇠 · 공개 수준 · 예매 설정 · 상태 · 공개 주소 · 작성 진행 단계 · 마지막 수정 시각)과 그 취소 규정 구간 · 판매
 * 중단 이력을 함께 저장하고 함께 읽는다({@link Event}). 행사는 1단계 기본 정보와 함께 처음 저장된다 — 빈 초안은 없다(docs/03 "임시저장은 자동으로").
 * <p>
 * <b>지운 행사는 없는 행사다.</b> 행사 삭제는 줄을 지우지 않고 삭제 시각을 남기고({@link #delete}), 그런 행사는 찾지 않는다(docs/01 "작성 중 ·
 * 삭제된 행사 — 없는 행사").
 * <p>
 * 날짜 · 회차는 일정, 도면은 도면이 따로 저장한다. 포스터는 열쇠만 저장한다 — 파일은 포스터 파일 저장소에 있다.
 */
public interface EventRepository {

    /**
     * 새 행사를 저장하고, id가 붙은 행사를 돌려준다.
     *
     * @param newEvent {@link Event#create}로 만든, id가 없는 행사
     * @throws IllegalArgumentException 이미 저장된 행사이거나, 고른 정식 카테고리가 카테고리 표에 없으면
     */
    Event add(Event newEvent);

    /** 지우지 않은 행사를 읽는다. 없거나 지운 행사면 비어 있다. */
    Optional<Event> findById(long id);

    /** 지우지 않은 행사를 공개 주소로 읽는다 — 관객 화면은 주소로만 행사를 가리킨다(링크 전용 행사를 번호로 짐작해 열지 못하게). */
    Optional<Event> findByPublicAddress(EventPublicAddress publicAddress);

    /** 그 공개 주소의 행사를 지웠는지 — 공유된 링크를 연 관객에게 없는 주소와 갈라 알린다. */
    boolean isDeleted(EventPublicAddress publicAddress);

    /**
     * 지우지 않은 행사를 읽고, 이 트랜잭션이 끝날 때까지 그 줄을 다른 변경에서 잠근다(FOR UPDATE) — 위저드 단계처럼 읽고 고쳐 저장하는 일에 쓴다.
     * <p>
     * 두 운영진(또는 한 사람의 두 탭)이 거의 동시에 같은 행사의 단계를 저장하면 뒤의 저장은 앞의 저장이 끝날 때까지 기다렸다가 바뀐 값을 읽는다 —
     * 서로 다른 단계를 저장해도 한쪽 단계가 묵은 값으로 덮이지 않고, 같은 값을 두 번 저장하면 뒤의 저장은 바뀐 것이 없어 기록도 남지 않는다.
     * <p>
     * <b>잠금 순서 — 운영진 계정 줄 · 주최자 줄 다음이다</b>(organizer 서비스의 {@code StaffAccountLocks} 표). 이 줄을 쥔 채 조작 기록을 넣으면
     * 조작한 사람의 계정 줄과 주최자 줄에 외래 키 확인 잠금이 걸리므로, 부르기 전에 그 두 줄을 먼저 잡는다.
     */
    Optional<Event> findByIdForUpdate(long id);

    /**
     * 지우지 않은 행사를 읽고, 이 트랜잭션이 끝날 때까지 그 줄에 외래 키 확인 잠금(FOR KEY SHARE)을 건다 — 행사를 고치지 않고 그 행사와 딸린 줄
     * (도면 · 입구 목록)을 여러 문장으로 읽는 동안 고치는 흐름을 막는 일(행사 복제)에 쓴다.
     * <p>
     * 그 행사를 고치는 흐름은 모두 먼저 이 줄을 FOR UPDATE로 잠그므로({@link #findByIdForUpdate}), 이 잠금을 쥔 동안 그 행사의 위저드 저장 · 도면 ·
     * 입구 편집은 기다린다 — 읽기 문장 사이에 편집이 커밋되지 않는다. 앞서 잡은 편집이 있으면 그쪽이 끝날 때까지 기다렸다가 바뀐 값을 읽는다. FOR
     * UPDATE와만 부딪혀, 그 행사를 가리키는 줄을 넣는 흐름(외래 키 확인 잠금)이나 같은 잠금끼리는 막지 않는다.
     * <p>
     * <b>잠금 순서 — 운영진 계정 줄 · 주최자 줄 다음이다</b>({@link #findByIdForUpdate}와 같은 자리).
     */
    Optional<Event> findByIdForKeyShare(long id);

    /**
     * 고친 행사를 저장한다 — 행사 줄의 칸을 모두 지금 값으로 쓰고, 취소 규정 구간은 통째로 바꾸고, 판매 중단 이력은 새로 생긴 중단을 넣고 끝난
     * 중단의 끝난 시각을 적는다. {@link #findByIdForUpdate}로 잠그고 읽은 뒤 부른다.
     *
     * @throws IllegalArgumentException 저장 전 행사이거나 표에 없는(지운) 행사이면, 고른 정식 카테고리가 카테고리 표에 없으면
     */
    void save(Event event);

    /**
     * 행사를 지운다 — 지운 시각만 적고 줄과 딸린 줄은 남긴다. {@link #findByIdForUpdate}로 잠근 뒤 부른다.
     *
     * @throws IllegalArgumentException 표에 없거나 이미 지운 행사이면
     */
    void delete(long eventId, Instant now);
}
