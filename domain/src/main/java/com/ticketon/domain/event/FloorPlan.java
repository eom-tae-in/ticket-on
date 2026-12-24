package com.ticketon.domain.event;

import com.ticketon.domain.error.NotFoundException;
import com.ticketon.domain.error.RuleViolationException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.LongUnaryOperator;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 도면 — 극장이 어떻게 생겼는가(docs/02 "두 개의 축", docs/14 "1층 — 도면"). 구역({@link Zone}), 블록({@link SeatBlock})과 그 안의 좌석
 * ({@link Seat}), 무대 위치를 갖는다. 위저드 3단계에서 만든다(docs/03 "행사 만들기 위저드" — 블록 · 구역 · 좌석 배치도 또는 정원).
 * <pre>
 * 【도면】 회차와 무관. 행사에 하나
 *   블록 ─ 좌석     ← 번호를 매김
 *   구역            ← 가격을 매김
 *     └─ 좌석을 구역에 배정
 * </pre>
 * <b>도면은 행사에 하나이고 회차마다 다를 수 없다</b>(docs/99 B "회차별 도면"). 회차마다 도면이 생기면 구역 기본가도 회차 수만큼 생겨 "기본가는
 * 하나, 회차에는 조정값만"(docs/05)이 성립하지 않는다. 판매 상태 · 판매 제외처럼 회차마다 다른 것은 재고가 회차 × 좌석으로 갖는다(#53). 다른 행사와
 * 도면을 같이 쓰지 않는다 — 행사를 복제하면 통째로 복사되고 그 뒤로 아무 관계가 없다(docs/02 "도면은 행사마다 따로 갖습니다",
 * {@link #copyZonesFor}, {@link #copyBlocksFrom}).
 * <ul>
 *   <li><b>구역</b> — 지정형은 좌석을 배정받고, 수량형은 정원만 있다. <b>수량형 구역에는 블록도 좌석도 없다</b> — 좌석을 배정하려 하면
 *       {@link EventErrorCode#QUANTITY_ZONE_HAS_NO_SEATS}로 막는다. 구역을 지우면 그 구역에 배정했던 좌석은 배정이 풀린다.</li>
 *   <li><b>블록</b> — 이름 + 행 × 열 덩어리를 얹으면 격자의 모든 자리에 좌석이 생긴다. 위치를 옮기고 각도를 돌린다(부채꼴 객석).</li>
 *   <li><b>이름 규칙</b> — 블록 이름은 자유 입력이지만 같은 이름의 블록 둘을 만들 수 없고({@link EventErrorCode#BLOCK_NAME_ALREADY_TAKEN}) 구역
 *       이름과도 겹칠 수 없다({@link EventErrorCode#BLOCK_NAME_TAKEN_BY_ZONE} — docs/02 "'R석'은 이미 구역 이름으로 쓰고 있습니다"). 구역 이름도
 *       블록 이름과 겹칠 수 없다({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK}, #42). 구역 이름끼리도 겹칠 수 없다
 *       ({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}): 스탠딩 구역이 여럿이면 구역 이름으로 나누고(docs/02 "설정 흐름") 수량형 티켓 표기가
 *       구역 이름으로 구역을 가리키므로("스탠딩A · 0091-2") 같은 이름의 구역 둘은 관객이 가를 수 없다. 이름은 앞뒤 공백을 걷고 NFC로 맞춘 값끼리
 *       글자 그대로 견준다.</li>
 *   <li><b>자동 이름</b> — 블록 이름을 비우면 "블록 1", "블록 2"를 붙인다(docs/02 "블록"). docs/99 E "행사 · 배치도" — 번호는 다른 블록 · 구역이 쓰고 있지
 *       않은 가장 작은 수다. 이름을 모두 비우고 블록 셋을 얹으면 "블록 1" · "블록 2" · "블록 3"이 되고, 직접 "블록 2"라고 지은 블록이 있으면 그
 *       번호는 건너뛴다.</li>
 *   <li><b>좌석</b> — 여러 좌석을 한 번에 구역에 배정(색칠)하거나 배정을 풀고, 속성(일반 · 휠체어 · 시야제한)을 정하고, 비활성화한다. 200석짜리
 *       소극장이 5분 안에 만들어져야 해서(docs/02 "에디터는 블록 단위") 좌석을 하나씩이 아니라 묶음으로 다룬다. 묶음 안에 도면에 없는 좌석이 하나라도
 *       있으면 아무것도 바꾸지 않는다.</li>
 *   <li><b>무대 위치</b> — 배치도 위의 한 점. 정하기 전에는 비어 있다.</li>
 *   <li><b>좌석 표기</b> — 블록이 하나면 "12열 7번", 여러 개면 "1층 12열 7번"({@link #labelOf}, {@link SeatLabel}).</li>
 * </ul>
 * <b>좌석의 정체성은 좌석 id다</b>({@link Seat}). 재고 · 티켓 · 검표가 좌석 id를 가리키고, 도면의 어떤 수정도 좌석의 id와 번호를 바꾸지 않는다 —
 * 블록 이름을 고치면 표기만 따라 바뀌고(티켓은 하나도 손대지 않는다, docs/07 "티켓이 직접 갖는 것과 가리키기만 하는 것"), 블록을 옮기거나 돌려도,
 * 다른 좌석을 비활성화해도 번호는 그대로다.
 * <p>
 * 언제 무엇을 고칠 수 있는지는 도면이 아니라 행사 상태가 정한다 — 구역 · 블록 · 좌석 · 무대를 고치는 위저드 3단계 저장은 행사가 바뀌는 항목마다
 * 수정 범위를 확인한 뒤 도면을 고친다({@link Event#addZone}, {@link Event#addBlock}, {@link Event#assignSeatsToZone} 등). 이름을 바꾸고 옮기고
 * 돌리고 좌석을 고치고 무대를 옮기는 일은 바뀌는 것이 있을 때만 그 확인을 부른다 — 확인을 받는 고치기는 같은 이름의 package-private 메서드다.
 * 판매가 끝나면 도면은 고정된다({@link EventEditTarget#FLOOR_PLAN}, {@link Event#requireEditable}). 판매 시작 뒤 티켓(예매 · 초대권, 취소 · 회수되지 않은 것)이 걸린 좌석은
 * 옮기거나 지울 수 없고 티켓이 있는 구역은 지울 수 없는 규칙은 재고가 본다(docs/04 "예매가 열린 뒤(판매 중) 수정 범위", {@link SeatsChanged}). 팔린 좌석이 있는
 * 블록의 이름을 바꾸면 "예매자에게 알릴까요?" 창을 띄운다(#110). 이 확인은 부르는 쪽이 한다. 지운 블록 · 좌석 · 구역을 기록으로 남기는 일은 저장소가
 * 한다 — 구역 · 블록 · 좌석은 지운 시각을 적고 줄을 남긴다(취소 · 회수된 티켓은 원래 좌석 · 구역을 그대로 가리킨다).
 * <p>
 * 입구 목록은 같은 도면에 속하지만 판매가 끝난 뒤에도 고칠 수 있어 따로 둔다({@link EventEntrances}).
 * <p>
 * 저장소에서 다시 읽을 때는 {@link #restore}를 쓴다. 구역 · 블록 · 좌석을 id로 고치는 일은 저장한 뒤에 한다.
 */
public final class FloorPlan {

    /** 바꾸기 전 확인이 없는 고치기 — 도면만 다룰 때(행사의 수정 범위를 보지 않을 때) 쓴다. */
    private static final Runnable NO_CHECK = () -> { };

    private final long eventId;
    private final List<Zone> zones;
    private final List<SeatBlock> blocks;
    private CanvasPoint stagePosition;
    /** 도면을 통째로 바꾸기 전의 좌석 — 취소된 표와 옛 자리의 표기에만 쓴다. */
    private final Map<Long, RetiredSeat> retiredSeats = new HashMap<>();

    private FloorPlan(long eventId, List<Zone> zones, List<SeatBlock> blocks, CanvasPoint stagePosition) {
        if (eventId < 1) {
            throw new IllegalArgumentException("행사 id는 1 이상이어야 합니다: " + eventId);
        }
        this.eventId = eventId;
        this.zones = new ArrayList<>(zones);
        this.blocks = new ArrayList<>(blocks);
        this.stagePosition = stagePosition;
        requireConsistent();
    }

    /** 빈 도면 — 구역 · 블록이 없고 무대 위치를 정하지 않았다(템플릿의 "빈 캔버스", docs/02 "템플릿 우선"). */
    public static FloorPlan empty(long eventId) {
        return new FloorPlan(eventId, List.of(), List.of(), null);
    }

    /**
     * 저장소에서 읽은 값으로 도면을 되살린다. 구역 · 블록 · 좌석은 모두 저장된 것(id가 있는 것)이어야 한다.
     *
     * @param stagePosition 무대 위치. 정하지 않았으면 null
     * @throws IllegalArgumentException id가 없거나 겹치면, 이름이 겹치면, 좌석이 도면에 없는 구역이나 수량형 구역에 배정돼 있으면
     */
    public static FloorPlan restore(long eventId, List<Zone> zones, List<SeatBlock> blocks, CanvasPoint stagePosition) {
        Objects.requireNonNull(zones, "zones");
        Objects.requireNonNull(blocks, "blocks");
        zones.forEach(zone -> requireSaved(zone.id().isPresent(), "구역"));
        blocks.forEach(block -> {
            requireSaved(block.id().isPresent(), "블록");
            block.seats().forEach(seat -> requireSaved(seat.id().isPresent(), "좌석"));
        });
        return new FloorPlan(eventId, zones, blocks, stagePosition);
    }

    /**
     * 도면을 통째로 바꾸기 전에 있던 좌석(docs/04 "배치가 다르면"). 고를 수 없게 꺼진 좌석으로 읽힌다.
     *
     * @param label 그때의 좌석 표기
     */
    public record RetiredSeat(Seat seat, SeatLabel label) {

        public RetiredSeat {
            Objects.requireNonNull(label, "label");
            if (seat.isActive()) {
                throw new IllegalArgumentException("없어진 좌석은 꺼져 있어야 합니다: " + label.value());
            }
        }
    }

    /** 저장소에서 읽은 도면에 바꾸기 전 좌석을 붙인다. */
    public FloorPlan withRetiredSeats(Collection<RetiredSeat> seats) {
        seats.forEach(retired -> retiredSeats.put(retired.seat().id().orElseThrow(), retired));
        return this;
    }

    /** 구역의 이름 · 종류 · 가격 · 정원이 모두 같은지 — 색은 달라도 된다. 좌석을 옮겨도 산 사람의 구역과 가격은 그대로여야 한다. */
    public boolean hasSameZonesAs(FloorPlan other) {
        return zoneTermsOf(this).equals(zoneTermsOf(other));
    }

    private static Set<List<Object>> zoneTermsOf(FloorPlan floorPlan) {
        return floorPlan.zones.stream().map(zone -> List.<Object>of(zone.name(), zone.kind(), zone.basePrice(), zone.capacity()))
                .collect(Collectors.toSet());
    }

    /**
     * 블록과 좌석을 새로 그린 도면의 것으로 모두 바꾼다 — 배치가 다른 곳으로 옮길 때만 쓴다(docs/02 "도면을 통째로 바꾸는 경우는 하나뿐입니다"). 구역은 이
     * 도면의 것을 그대로 쓴다.
     *
     * @param drawn 새로 그린 도면 — 이 행사에서 복사해 고친 것
     * @throws IllegalArgumentException 구역이 다르면 — 먼저 {@link #hasSameZonesAs}로 본다
     */
    public void replaceBlocksWith(FloorPlan drawn) {
        if (!hasSameZonesAs(drawn)) {
            throw new IllegalArgumentException("구역이 다른 도면으로 바꿀 수 없습니다: 행사 " + eventId);
        }
        blocks.clear();
        copyBlocksFrom(drawn);
        stagePosition = drawn.stagePosition;
    }

    /**
     * 행사 복제의 도면 복사 1단계 — 이 도면의 구역과 무대 위치를 복제본 행사의 새 도면으로 복사한다(docs/04 "도면은 통째로 복사됩니다"). 구역은
     * 종류 · 이름 · 색 · 기본가 · 정원을 그대로 가져오되 새 구역(id 없음)이다 — 원본과 줄을 같이 쓰지 않아, 복제본을 고쳐도 원본은 그대로다
     * (docs/02 "도면은 행사마다 따로 갖습니다").
     * <p>
     * 블록 · 좌석은 아직 담지 않는다. 좌석은 구역을 id로 가리키므로, 새 구역을 저장해 id가 붙은 뒤 2단계({@link #copyBlocksFrom})에서 얹는다. 지운
     * 구역 · 블록 · 좌석은 도면에 없으므로 복사하지 않는다 — 복제본은 원본의 지금 도면에서 시작한다.
     *
     * @param newEventId 복제본 행사의 id
     * @return 구역 · 무대 위치만 있는 복제본의 도면
     * @throws IllegalArgumentException 이 도면의 행사 id를 넘기면
     */
    public FloorPlan copyZonesFor(long newEventId) {
        if (newEventId == eventId) {
            throw new IllegalArgumentException("복제본은 다른 행사입니다: 행사 " + eventId);
        }
        return new FloorPlan(newEventId, zones.stream().map(Zone::copy).toList(), List.of(), stagePosition);
    }

    /**
     * 행사 복제의 도면 복사 2단계 — 1단계({@link #copyZonesFor})로 복사해 저장한 이 도면에 원본 도면의 블록을 좌석과 함께 복사해 얹는다. 블록은
     * 이름 · 크기 · 위치 · 각도를, 좌석은 번호 · 구역 배정 · 속성 · 활성을 그대로 가져오고 모두 새 것(id 없음)이다. 좌석이 가리키는 구역은 원본
     * 구역과 이름 · 종류가 같은 이 도면의 구역이다 — 구역 이름은 도면 안에서 겹치지 않는다. 블록은 원본에서 얹은 순서대로 얹는다.
     *
     * @param source 복제하는 원본 도면 — 저장소에서 읽은 것
     * @throws IllegalStateException 이 도면에 블록이 이미 있거나, 원본 구역과 이름 · 종류가 같은 구역이 이 도면에 없거나 저장 전이면 — 1단계로
     *                               복사해 저장한 도면에만 부른다
     */
    public void copyBlocksFrom(FloorPlan source) {
        Objects.requireNonNull(source, "source");
        if (!blocks.isEmpty()) {
            throw new IllegalStateException("블록이 이미 있는 도면에는 원본의 블록을 복사하지 않습니다: 행사 " + eventId);
        }
        Map<Long, Long> copiedZoneIds = new HashMap<>();
        for (Zone sourceZone : source.zones) {
            copiedZoneIds.put(sourceZone.id().orElseThrow(), copiedZoneIdOf(sourceZone));
        }
        LongUnaryOperator copiedZoneIdOf = sourceZoneId -> Objects.requireNonNull(copiedZoneIds.get(sourceZoneId),
                () -> "원본 도면에 없는 구역을 가리키는 좌석입니다: 구역 " + sourceZoneId);
        source.blocks.forEach(block -> blocks.add(block.copy(copiedZoneIdOf)));
    }

    /** 원본 구역을 1단계에서 복사해 저장한 이 도면의 구역 id. */
    private long copiedZoneIdOf(Zone sourceZone) {
        Zone copied = zones.stream()
                .filter(zone -> zone.name().equals(sourceZone.name()) && zone.kind() == sourceZone.kind())
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("원본 구역을 복사한 구역이 없습니다: 행사 " + eventId + ", 구역 "
                        + sourceZone.name().value()));
        return copied.id().orElseThrow(() -> new IllegalStateException("저장 전 구역에는 좌석을 배정하지 않습니다 — 1단계로 복사한 도면을 "
                + "저장한 뒤에 부릅니다: 행사 " + eventId));
    }

    /**
     * 지정형 구역을 더한다. 아직 배정된 좌석이 없다.
     *
     * @return 더한 구역(아직 id 없음)
     * @throws RuleViolationException 같은 이름의 구역이 있거나({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}), 블록 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK})
     */
    public Zone addDesignatedZone(ZoneName name, ZoneColor color, ZoneBasePrice basePrice) {
        requireZoneNameAvailable(name, null);
        Zone zone = Zone.newDesignated(name, color, basePrice);
        zones.add(zone);
        return zone;
    }

    /**
     * 수량형 구역을 더한다 — 정원 입력만으로 끝난다.
     *
     * @return 더한 구역(아직 id 없음)
     * @throws RuleViolationException 같은 이름의 구역이 있거나({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}), 블록 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK})
     */
    public Zone addQuantityZone(ZoneName name, ZoneColor color, ZoneBasePrice basePrice, ZoneCapacity capacity) {
        requireZoneNameAvailable(name, null);
        Zone zone = Zone.newQuantity(name, color, basePrice, capacity);
        zones.add(zone);
        return zone;
    }

    /**
     * 그 종류의 구역을 더한다 — 위저드 3단계의 "구역 추가"(docs/02 "설정 흐름"). 지정형은 블록 배치 · 좌석 생성 · 구역 배정이 이어지고, 수량형은
     * 정원 입력만으로 끝난다.
     *
     * @return 더한 구역(아직 id 없음)
     * @throws RuleViolationException 수량형인데 정원이 없거나({@link EventErrorCode#ZONE_CAPACITY_REQUIRED}), 지정형인데 정원이 있거나
     *                                ({@link EventErrorCode#ZONE_CAPACITY_ONLY_FOR_QUANTITY}), 같은 이름의 구역이 있거나
     *                                ({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}), 블록 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK})
     */
    public Zone addZone(ZoneKind kind, ZoneSettings settings) {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(settings, "settings");
        requireCapacityFits(kind, settings, null);
        if (kind == ZoneKind.QUANTITY) {
            return addQuantityZone(settings.name(), settings.color(), settings.basePrice(), settings.capacity());
        }
        return addDesignatedZone(settings.name(), settings.color(), settings.basePrice());
    }

    /**
     * 구역 한 줄을 새 칸으로 고치면 바뀌는 항목 — 상태별 수정 범위 표의 단위로 나눈다({@link ZoneSettings#changedEditTargets}). 아무것도 바꾸지
     * 않는다 — 부르는 쪽이 바뀌는 항목마다 수정 범위를 확인한 뒤 {@link #changeZone}을 부른다.
     *
     * @return 바뀌는 항목. 바뀌는 것이 없으면 비어 있다
     * @throws NotFoundException      도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     * @throws RuleViolationException 수량형인데 정원이 없거나({@link EventErrorCode#ZONE_CAPACITY_REQUIRED}), 지정형인데 정원이 있으면
     *                                ({@link EventErrorCode#ZONE_CAPACITY_ONLY_FOR_QUANTITY})
     */
    public Set<EventEditTarget> changedEditTargets(long zoneId, ZoneSettings newSettings) {
        Objects.requireNonNull(newSettings, "newSettings");
        Zone zone = zone(zoneId);
        requireCapacityFits(zone.kind(), newSettings, zoneId);
        return zone.settings().changedEditTargets(newSettings);
    }

    /**
     * 구역 한 줄을 새 칸으로 고친다 — 위저드 3단계에서 구역 한 줄을 저장할 때 칸을 모두 보낸다. 종류는 바꾸지 않는다({@link Zone}). 하나라도
     * 막히면 아무것도 바꾸지 않는다.
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException      도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     * @throws RuleViolationException 수량형인데 정원이 없거나({@link EventErrorCode#ZONE_CAPACITY_REQUIRED}), 지정형인데 정원이 있거나
     *                                ({@link EventErrorCode#ZONE_CAPACITY_ONLY_FOR_QUANTITY}), 다른 구역이 쓰는 이름이거나
     *                                ({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}), 블록 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK})
     */
    public boolean changeZone(long zoneId, ZoneSettings newSettings) {
        Objects.requireNonNull(newSettings, "newSettings");
        Zone zone = zone(zoneId);
        requireCapacityFits(zone.kind(), newSettings, zoneId);
        requireZoneNameAvailable(newSettings.name(), zone);
        boolean changed = zone.rename(newSettings.name());
        changed |= zone.changeColor(newSettings.color());
        changed |= zone.changeBasePrice(newSettings.basePrice());
        if (newSettings.capacity() != null) {
            changed |= zone.changeCapacity(newSettings.capacity());
        }
        return changed;
    }

    /**
     * 구역 이름을 바꾼다. 수량형 티켓 표기("스탠딩A · 0091-2")도 따라 바뀐다 — 티켓은 구역을 가리키기만 한다(docs/07).
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException      도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     * @throws RuleViolationException 다른 구역이 쓰는 이름이거나({@link EventErrorCode#ZONE_NAME_ALREADY_TAKEN}), 블록 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#ZONE_NAME_TAKEN_BY_BLOCK})
     */
    public boolean renameZone(long zoneId, ZoneName newName) {
        Objects.requireNonNull(newName, "newName");
        Zone zone = zone(zoneId);
        requireZoneNameAvailable(newName, zone);
        return zone.rename(newName);
    }

    /**
     * 구역 색을 바꾼다.
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException 도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     */
    public boolean changeZoneColor(long zoneId, ZoneColor newColor) {
        return zone(zoneId).changeColor(newColor);
    }

    /**
     * 구역 기본가를 바꾼다. 판매 중이면 신규 예매부터 적용된다 — 이미 산 표는 결제 금액을 직접 가진다(docs/04, docs/07).
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException 도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     */
    public boolean changeZoneBasePrice(long zoneId, ZoneBasePrice newBasePrice) {
        return zone(zoneId).changeBasePrice(newBasePrice);
    }

    /**
     * 수량형 구역의 정원을 바꾼다. 판매를 시작한 뒤 판매 수량 아래로 줄이지 못하게 하는 일은 재고가 한다(#53, #64).
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException     도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     * @throws IllegalStateException 지정형 구역이면 — 지정형의 자리는 배정한 좌석이다. 부르는 쪽이 구역 종류를 보고 부른다
     */
    public boolean changeZoneCapacity(long zoneId, ZoneCapacity newCapacity) {
        return zone(zoneId).changeCapacity(newCapacity);
    }

    /**
     * 구역을 지운다. 그 구역에 배정했던 좌석은 배정이 풀린다 — 비활성 좌석도 같다. 티켓이 있는 구역을 지울 수 있는지는 재고가 본다.
     *
     * @throws NotFoundException 도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     */
    public void removeZone(long zoneId) {
        Zone zone = zone(zoneId);
        allSeats().stream().filter(seat -> seat.isIn(zoneId)).forEach(Seat::unassign);
        zones.remove(zone);
    }

    /**
     * 블록을 얹는다 — 행 × 열 격자의 모든 자리에 활성 · 일반 · 구역 없는 좌석이 생긴다. 이름을 비웠으면 "블록 N"을 붙인다.
     *
     * @param requestedName 블록 이름. 비웠으면 null — 다른 블록 · 구역이 쓰지 않는 가장 작은 N으로 "블록 N"을 붙인다
     * @return 얹은 블록(블록 · 좌석 모두 아직 id 없음)
     * @throws RuleViolationException 같은 이름의 블록이 있거나({@link EventErrorCode#BLOCK_NAME_ALREADY_TAKEN}), 구역 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#BLOCK_NAME_TAKEN_BY_ZONE})
     */
    public SeatBlock addBlock(BlockName requestedName, BlockSize size, CanvasPoint position, BlockAngle angle) {
        BlockName name = resolveBlockName(requestedName, null);
        SeatBlock block = SeatBlock.newBlock(name, size, position, angle);
        blocks.add(block);
        return block;
    }

    /**
     * 좌석 템플릿으로 시작한다 — 지금 블록을 모두 지우고 템플릿의 블록을 얹는다(docs/02 "템플릿 우선"). 구역과 무대 위치는 그대로 둔다.
     *
     * @param replaceBlocks 지금 배치를 지우는 것을 확인했는지. 블록이 없으면 보지 않는다
     * @return 지운 블록. 없었으면 비어 있다
     * @throws RuleViolationException 블록이 있는데 확인하지 않았거나({@link EventErrorCode#SEATING_TEMPLATE_REPLACES_BLOCKS}), 템플릿의 블록 이름을
     *                                구역 이름으로 쓰고 있으면({@link EventErrorCode#BLOCK_NAME_TAKEN_BY_ZONE}) — 막히면 아무것도 바뀌지 않는다
     */
    public List<SeatBlock> applyTemplate(SeatingTemplate template, boolean replaceBlocks) {
        Objects.requireNonNull(template, "template");
        if (!blocks.isEmpty() && !replaceBlocks) {
            throw new RuleViolationException(EventErrorCode.SEATING_TEMPLATE_REPLACES_BLOCKS, "행사 " + eventId);
        }
        List<SeatBlock> removed = List.copyOf(blocks);
        blocks.clear();
        try {
            template.blocks().forEach(block -> addBlock(block.name(), block.size(), block.position(), block.angle()));
        } catch (RuleViolationException nameTaken) {
            blocks.clear();
            blocks.addAll(removed);
            throw nameTaken;
        }
        return removed;
    }

    /**
     * 블록 이름을 바꾼다. 이미 팔린 표의 표기도 따라 바뀐다 — 이름은 블록 한 곳에만 있고 티켓은 좌석을 가리키기만 한다. 이력은 남기지 않는다
     * (docs/02 "판매 중에도 블록 이름을 고칠 수 있습니다"). 좌석의 id와 번호는 그대로다.
     *
     * @param requestedName 새 이름. 비웠으면 null — 블록을 얹을 때처럼 "블록 N"을 붙인다
     * @return 바뀌었는지 — 지금과 같으면 false. 바뀌었고 팔린 좌석이 있으면 "예매자에게 알릴까요?" 창을 띄운다(#110)
     * @throws NotFoundException      도면에 없는 블록이면({@link EventErrorCode#BLOCK_NOT_FOUND})
     * @throws RuleViolationException 다른 블록이 쓰는 이름이거나({@link EventErrorCode#BLOCK_NAME_ALREADY_TAKEN}), 구역 이름으로 쓰고 있으면
     *                                ({@link EventErrorCode#BLOCK_NAME_TAKEN_BY_ZONE})
     */
    public boolean renameBlock(long blockId, BlockName requestedName) {
        return renameBlock(blockId, requestedName, NO_CHECK);
    }

    /**
     * {@link #renameBlock(long, BlockName)}와 같되, 이름이 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다 — 행사가 수정 범위를 확인하는 자리다
     * ({@link Event#renameBlock}). 지금과 같은 이름이면 부르지 않는다. 확인이 막으면 아무것도 바꾸지 않는다.
     */
    boolean renameBlock(long blockId, BlockName requestedName, Runnable beforeChange) {
        SeatBlock block = block(blockId);
        BlockName newName = requestedName == null ? automaticBlockName(block) : requestedName;
        if (newName.equals(block.name())) {
            return false;
        }
        beforeChange.run();
        requireBlockNameAvailable(newName, block);
        return block.rename(newName);
    }

    /**
     * 블록을 옮긴다. 좌석은 블록 안의 자리 · 번호 그대로 함께 옮겨진다.
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException 도면에 없는 블록이면({@link EventErrorCode#BLOCK_NOT_FOUND})
     */
    public boolean moveBlock(long blockId, CanvasPoint newPosition) {
        return moveBlock(blockId, newPosition, NO_CHECK);
    }

    /** {@link #moveBlock(long, CanvasPoint)}와 같되, 위치가 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#moveBlock}). */
    boolean moveBlock(long blockId, CanvasPoint newPosition, Runnable beforeChange) {
        Objects.requireNonNull(newPosition, "newPosition");
        SeatBlock block = block(blockId);
        if (newPosition.equals(block.position())) {
            return false;
        }
        beforeChange.run();
        return block.moveTo(newPosition);
    }

    /**
     * 블록을 돌린다(부채꼴 객석). 좌석은 블록 안의 자리 · 번호 그대로 함께 돌아간다.
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     * @throws NotFoundException 도면에 없는 블록이면({@link EventErrorCode#BLOCK_NOT_FOUND})
     */
    public boolean rotateBlock(long blockId, BlockAngle newAngle) {
        return rotateBlock(blockId, newAngle, NO_CHECK);
    }

    /** {@link #rotateBlock(long, BlockAngle)}와 같되, 각도가 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#rotateBlock}). */
    boolean rotateBlock(long blockId, BlockAngle newAngle, Runnable beforeChange) {
        Objects.requireNonNull(newAngle, "newAngle");
        SeatBlock block = block(blockId);
        if (newAngle.equals(block.angle())) {
            return false;
        }
        beforeChange.run();
        return block.rotateTo(newAngle);
    }

    /**
     * 블록을 그 안의 좌석과 함께 지운다. 티켓이 걸린 좌석이 있는 블록을 지울 수 있는지는 재고가 본다.
     *
     * @return 지운 블록 — 좌석이 함께 빠졌음을 재고에 알리는 데 쓴다({@link SeatBlockRemoved})
     * @throws NotFoundException 도면에 없는 블록이면({@link EventErrorCode#BLOCK_NOT_FOUND})
     */
    public SeatBlock removeBlock(long blockId) {
        SeatBlock block = block(blockId);
        blocks.remove(block);
        return block;
    }

    /**
     * 좌석들을 지정형 구역에 배정한다(색칠). 다른 구역에 배정돼 있던 좌석은 이 구역으로 옮겨진다.
     *
     * @return 하나라도 바뀌었는지
     * @throws NotFoundException      도면에 없는 구역이거나({@link EventErrorCode#ZONE_NOT_FOUND}) 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     * @throws RuleViolationException 수량형 구역이면({@link EventErrorCode#QUANTITY_ZONE_HAS_NO_SEATS})
     */
    public boolean assignSeatsToZone(Set<Long> seatIds, long zoneId) {
        return assignSeatsToZone(seatIds, zoneId, NO_CHECK);
    }

    /**
     * {@link #assignSeatsToZone(Set, long)}와 같되, 하나라도 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#assignSeatsToZone}).
     * 없는 구역 · 좌석은 그 전에 막는다.
     */
    boolean assignSeatsToZone(Set<Long> seatIds, long zoneId, Runnable beforeChange) {
        Zone zone = zone(zoneId);
        return changeEach(requireSeats(seatIds), seat -> !seat.isIn(zoneId), () -> {
            beforeChange.run();
            if (!zone.takesSeats()) {
                throw new RuleViolationException(EventErrorCode.QUANTITY_ZONE_HAS_NO_SEATS, "행사 " + eventId + ", 구역 " + zoneId);
            }
        }, seat -> seat.assignTo(zoneId));
    }

    /**
     * 좌석들의 구역 배정을 푼다(색 지우기).
     *
     * @return 하나라도 바뀌었는지
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public boolean unassignSeats(Set<Long> seatIds) {
        return unassignSeats(seatIds, NO_CHECK);
    }

    /** {@link #unassignSeats(Set)}와 같되, 하나라도 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#unassignSeats}). */
    boolean unassignSeats(Set<Long> seatIds, Runnable beforeChange) {
        return changeEach(requireSeats(seatIds), seat -> seat.zoneId().isPresent(), beforeChange, Seat::unassign);
    }

    /**
     * 좌석들의 속성을 정한다 — 일반 · 휠체어 · 시야제한.
     *
     * @return 하나라도 바뀌었는지
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public boolean changeSeatAttribute(Set<Long> seatIds, SeatAttribute attribute) {
        return changeSeatAttribute(seatIds, attribute, NO_CHECK);
    }

    /** {@link #changeSeatAttribute(Set, SeatAttribute)}와 같되, 하나라도 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#changeSeatAttribute}). */
    boolean changeSeatAttribute(Set<Long> seatIds, SeatAttribute attribute, Runnable beforeChange) {
        Objects.requireNonNull(attribute, "attribute");
        return changeEach(requireSeats(seatIds), seat -> seat.attribute() != attribute, beforeChange,
                seat -> seat.changeAttribute(attribute));
    }

    /**
     * 좌석들을 비활성화한다 — 통로 · 기둥 같은 빈 자리로 둔다. 번호는 다시 매기지 않고, 구역 · 속성은 그대로 둔다. 티켓이 걸린 좌석을 끌 수
     * 있는지는 재고가 본다.
     *
     * @return 하나라도 바뀌었는지
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public boolean deactivateSeats(Set<Long> seatIds) {
        return changeSeatActivation(seatIds, false, NO_CHECK);
    }

    /**
     * 비활성 좌석들을 다시 켠다 — 같은 좌석이 같은 번호로 돌아온다.
     *
     * @return 하나라도 바뀌었는지
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public boolean activateSeats(Set<Long> seatIds) {
        return changeSeatActivation(seatIds, true, NO_CHECK);
    }

    /**
     * 좌석들을 켜거나 끈다({@link #activateSeats}, {@link #deactivateSeats}). 하나라도 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다
     * ({@link Event#changeSeatActivation}).
     */
    boolean changeSeatActivation(Set<Long> seatIds, boolean active, Runnable beforeChange) {
        return changeEach(requireSeats(seatIds), seat -> seat.isActive() != active, beforeChange, seat -> seat.changeActive(active));
    }

    /**
     * 무대 위치를 정한다.
     *
     * @return 바뀌었는지 — 지금과 같으면 false
     */
    public boolean placeStage(CanvasPoint position) {
        return placeStage(position, NO_CHECK);
    }

    /** {@link #placeStage(CanvasPoint)}와 같되, 위치가 바뀔 때만 바꾸기 전에 {@code beforeChange}를 부른다({@link Event#placeStage}). */
    boolean placeStage(CanvasPoint position, Runnable beforeChange) {
        Objects.requireNonNull(position, "position");
        if (position.equals(stagePosition)) {
            return false;
        }
        beforeChange.run();
        stagePosition = position;
        return true;
    }

    /**
     * 좌석 표기 — 블록이 하나면 "12열 7번", 여러 개면 "1층 12열 7번". 지금의 블록 이름 · 블록 수로 만든다.
     *
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public SeatLabel labelOf(long seatId) {
        if (retiredSeats.containsKey(seatId)) {
            return retiredSeats.get(seatId).label();
        }
        Seat seat = seat(seatId);
        SeatBlock block = blocks.stream().filter(candidate -> candidate.contains(seat)).findFirst().orElseThrow();
        return SeatLabel.of(block.name(), seat.number(), blocks.size());
    }

    /**
     * 그 구역에 배정된 활성 좌석 — 블록 순서, 같은 블록은 행 · 번호 순서. 수량형 구역은 늘 비어 있다.
     *
     * @throws NotFoundException 도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     */
    public List<Seat> seatsIn(long zoneId) {
        zone(zoneId);
        return allSeats().stream().filter(Seat::isActive).filter(seat -> seat.isIn(zoneId)).toList();
    }

    /**
     * 그 구역.
     *
     * @throws NotFoundException 도면에 없는 구역이면({@link EventErrorCode#ZONE_NOT_FOUND})
     */
    public Zone zone(long zoneId) {
        return zones.stream()
                .filter(zone -> zone.hasId(zoneId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(EventErrorCode.ZONE_NOT_FOUND, "행사 " + eventId + ", 구역 " + zoneId));
    }

    /**
     * 그 블록.
     *
     * @throws NotFoundException 도면에 없는 블록이면({@link EventErrorCode#BLOCK_NOT_FOUND})
     */
    public SeatBlock block(long blockId) {
        return blocks.stream()
                .filter(block -> block.hasId(blockId))
                .findFirst()
                .orElseThrow(() -> new NotFoundException(EventErrorCode.BLOCK_NOT_FOUND, "행사 " + eventId + ", 블록 " + blockId));
    }

    /**
     * 그 좌석.
     *
     * @throws NotFoundException 도면에 없는 좌석이면({@link EventErrorCode#SEAT_NOT_FOUND})
     */
    public Seat seat(long seatId) {
        return blocks.stream()
                .flatMap(block -> block.findSeat(seatId).stream())
                .findFirst()
                .or(() -> Optional.ofNullable(retiredSeats.get(seatId)).map(RetiredSeat::seat))
                .orElseThrow(() -> new NotFoundException(EventErrorCode.SEAT_NOT_FOUND, "행사 " + eventId + ", 좌석 " + seatId));
    }

    public long eventId() {
        return eventId;
    }

    /** 구역 — 더한 순서. */
    public List<Zone> zones() {
        return Collections.unmodifiableList(zones);
    }

    /** 블록 — 얹은 순서. */
    public List<SeatBlock> blocks() {
        return Collections.unmodifiableList(blocks);
    }

    /** 무대 위치. 정하지 않았으면 비어 있다. */
    public Optional<CanvasPoint> stagePosition() {
        return Optional.ofNullable(stagePosition);
    }

    private BlockName resolveBlockName(BlockName requestedName, SeatBlock excluded) {
        if (requestedName == null) {
            return automaticBlockName(excluded);
        }
        requireBlockNameAvailable(requestedName, excluded);
        return requestedName;
    }

    private BlockName automaticBlockName(SeatBlock excluded) {
        for (int sequence = 1; ; sequence++) {
            BlockName candidate = BlockName.automatic(sequence);
            if (!isTakenByOtherBlock(candidate.value(), excluded) && !isTakenByOtherZone(candidate.value(), null)) {
                return candidate;
            }
        }
    }

    private void requireBlockNameAvailable(BlockName name, SeatBlock excluded) {
        if (isTakenByOtherBlock(name.value(), excluded)) {
            throw new RuleViolationException(EventErrorCode.BLOCK_NAME_ALREADY_TAKEN, "행사 " + eventId + ", 블록 이름 " + name.value());
        }
        if (isTakenByOtherZone(name.value(), null)) {
            throw new RuleViolationException(EventErrorCode.BLOCK_NAME_TAKEN_BY_ZONE, "행사 " + eventId + ", 블록 이름 " + name.value());
        }
    }

    private void requireZoneNameAvailable(ZoneName name, Zone excluded) {
        Objects.requireNonNull(name, "name");
        if (isTakenByOtherZone(name.value(), excluded)) {
            throw new RuleViolationException(EventErrorCode.ZONE_NAME_ALREADY_TAKEN, "행사 " + eventId + ", 구역 이름 " + name.value());
        }
        if (isTakenByOtherBlock(name.value(), null)) {
            throw new RuleViolationException(EventErrorCode.ZONE_NAME_TAKEN_BY_BLOCK, "행사 " + eventId + ", 구역 이름 " + name.value());
        }
    }

    /** 수량형은 정원이 있고 지정형은 없다 — 지정형의 자리는 배정한 좌석이다(docs/02 "설정 흐름"). */
    private void requireCapacityFits(ZoneKind kind, ZoneSettings settings, Long zoneId) {
        String detail = "행사 " + eventId + (zoneId == null ? ", 새 구역" : ", 구역 " + zoneId);
        if (kind == ZoneKind.QUANTITY && settings.capacity() == null) {
            throw new RuleViolationException(EventErrorCode.ZONE_CAPACITY_REQUIRED, detail);
        }
        if (kind == ZoneKind.DESIGNATED && settings.capacity() != null) {
            throw new RuleViolationException(EventErrorCode.ZONE_CAPACITY_ONLY_FOR_QUANTITY, detail);
        }
    }

    private boolean isTakenByOtherBlock(String name, SeatBlock excluded) {
        return blocks.stream().filter(block -> block != excluded).anyMatch(block -> block.name().value().equals(name));
    }

    private boolean isTakenByOtherZone(String name, Zone excluded) {
        return zones.stream().filter(zone -> zone != excluded).anyMatch(zone -> zone.name().value().equals(name));
    }

    /**
     * 그 좌석들 — 하나라도 도면에 없으면 막는다. 좌석 id로 찾는 표를 한 번 만들어 쓴다 — 블록 하나가 2,500석까지라 좌석마다 도면 전체를 훑으면
     * 묶음이 커질수록 느려진다.
     */
    private List<Seat> requireSeats(Set<Long> seatIds) {
        Objects.requireNonNull(seatIds, "seatIds");
        Map<Long, Seat> seatsById = new HashMap<>();
        for (Seat seat : allSeats()) {
            seat.id().ifPresent(seatId -> seatsById.put(seatId, seat));
        }
        List<Seat> seats = new ArrayList<>(seatIds.size());
        for (Long seatId : seatIds) {
            Seat seat = seatsById.get(Objects.requireNonNull(seatId, "seatId"));
            if (seat == null) {
                throw new NotFoundException(EventErrorCode.SEAT_NOT_FOUND, "행사 " + eventId + ", 좌석 " + seatId);
            }
            seats.add(seat);
        }
        return seats;
    }

    /**
     * 좌석마다 바뀌는지 보고, 하나라도 바뀌면 {@code beforeChange}를 부른 뒤 바뀌는 좌석만 바꾼다. 확인이 막으면 아무것도 바꾸지 않는다.
     *
     * @return 하나라도 바뀌었는지
     */
    private static boolean changeEach(List<Seat> seats, Predicate<Seat> changes, Runnable beforeChange, Consumer<Seat> change) {
        List<Seat> changing = seats.stream().filter(changes).toList();
        if (changing.isEmpty()) {
            return false;
        }
        beforeChange.run();
        changing.forEach(change);
        return true;
    }

    private List<Seat> allSeats() {
        return blocks.stream().flatMap(block -> block.seats().stream()).toList();
    }

    private void requireConsistent() {
        Set<String> zoneNames = new HashSet<>();
        Set<Long> zoneIds = new HashSet<>();
        for (Zone zone : zones) {
            Objects.requireNonNull(zone, "zone");
            if (!zoneNames.add(zone.name().value())) {
                throw new IllegalArgumentException("구역 이름이 겹칩니다: 행사 " + eventId + ", " + zone.name().value());
            }
            zone.id().ifPresent(zoneId -> requireUnique(zoneIds, zoneId, "구역"));
        }
        Set<String> blockNames = new HashSet<>();
        Set<Long> blockIds = new HashSet<>();
        Set<Long> seatIds = new HashSet<>();
        for (SeatBlock block : blocks) {
            Objects.requireNonNull(block, "block");
            String blockName = block.name().value();
            if (!blockNames.add(blockName) || zoneNames.contains(blockName)) {
                throw new IllegalArgumentException("블록 이름이 다른 블록이나 구역과 겹칩니다: 행사 " + eventId + ", " + blockName);
            }
            block.id().ifPresent(blockId -> requireUnique(blockIds, blockId, "블록"));
            for (Seat seat : block.seats()) {
                seat.id().ifPresent(seatId -> requireUnique(seatIds, seatId, "좌석"));
                seat.zoneId().ifPresent(zoneId -> requireSeatZone(block, seat, zoneId));
            }
        }
    }

    private void requireSeatZone(SeatBlock block, Seat seat, long zoneId) {
        Zone zone = zones.stream()
                .filter(candidate -> candidate.hasId(zoneId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "도면에 없는 구역에 배정된 좌석입니다: " + block.name().value() + " " + seat.number().text() + ", 구역 " + zoneId));
        if (!zone.takesSeats()) {
            throw new IllegalArgumentException("수량형 구역에 배정된 좌석입니다: " + block.name().value() + " " + seat.number().text());
        }
    }

    private static void requireUnique(Set<Long> seen, long id, String what) {
        if (!seen.add(id)) {
            throw new IllegalArgumentException(what + " id가 겹칩니다: " + id);
        }
    }

    private static void requireSaved(boolean saved, String what) {
        if (!saved) {
            throw new IllegalArgumentException("저장소에서 읽은 도면의 " + what + "에 id가 없습니다");
        }
    }
}
