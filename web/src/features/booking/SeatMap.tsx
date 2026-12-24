"use client";

import { Minus, Plus } from "lucide-react";
import { useMemo, useRef, useState, type KeyboardEvent, type MouseEvent } from "react";
import { formatWon } from "@/shared/lib/money";
import { mapBounds, seatCenter, STAGE_SIZE, stagePosition, type Point } from "@/shared/seatmap/geometry";
import { nearestSeat, type Direction } from "@/shared/seatmap/nearestSeat";
import { IconButton } from "@/shared/ui/IconButton";
import { Seat, type SeatState } from "@/shared/ui/Seat";
import { Stage } from "@/shared/ui/Stage";
import type { SeatChoice, SeatSelection, ZoneChoice } from "./seatHoldApi";
import { usePanZoom } from "./usePanZoom";

/** 배율 1에서 배치도 좌표 1이 차지하는 px. 좌석 한 칸(20)이 30px, 그 안의 좌석이 24px이다 */
const PIXELS_PER_UNIT = 1.5;
const SEAT_PIXELS = 24;
const PITCH_PIXELS = 30;
const PADDING = 24;

/** 좌석 한 칸이 이보다 작게 보이면 손가락으로 고르기 어렵다. 누르면 고르는 대신 그 자리를 키운다 */
const TOUCHABLE_PITCH = 26;
const TOUCH_ZOOM_SCALE = 1.4;
const BUTTON_ZOOM = 1.5;

const ATTRIBUTE_NAMES = { GENERAL: "", WHEELCHAIR: ", 휠체어석", RESTRICTED_VIEW: ", 시야제한석" };
const ARROWS: readonly string[] = ["ArrowUp", "ArrowDown", "ArrowLeft", "ArrowRight"] satisfies Direction[];

type SeatMapProps = {
  selection: SeatSelection;
  stateOf: (seat: SeatChoice) => SeatState;
  /** 이 구역만 보인다. 없으면 모두 */
  zoneFilter?: number;
  onPress: (seat: SeatChoice) => void;
};

/** 관객의 좌석 배치도 — 두 손가락으로 키우고 끌어서 옮긴다. 키보드로는 화살표로 옮기고 Enter로 고른다 */
export function SeatMap({ selection: { stage, blocks, zones }, stateOf, zoneFilter, onPress }: SeatMapProps) {
  const bounds = useMemo(() => mapBounds(stage, blocks), [stage, blocks]);
  const content = {
    width: (bounds.right - bounds.left) * PIXELS_PER_UNIT + PADDING * 2,
    height: (bounds.bottom - bounds.top) * PIXELS_PER_UNIT + PADDING * 2,
  };
  const { frameRef, viewport, zoomBy, zoomTo, reveal, wasDragged, touched } = usePanZoom(content);
  const layerRef = useRef<HTMLDivElement>(null);
  const [focusedSeatId, setFocusedSeatId] = useState<number>();

  const seats = useMemo(() => {
    const pixelOf = ({ x, y }: Point) => ({
      x: (x - bounds.left) * PIXELS_PER_UNIT + PADDING,
      y: (y - bounds.top) * PIXELS_PER_UNIT + PADDING,
    });
    return blocks.flatMap((block) =>
      block.seats.map((seat) => ({
        seat,
        angleDegrees: block.angleDegrees,
        center: pixelOf(seatCenter(block, seat.gridRow, seat.gridColumn)),
      })),
    );
  }, [blocks, bounds]);
  const zonesById = useMemo(() => new Map(zones.map((zone) => [zone.zoneId, zone])), [zones]);

  // 내가 고른 좌석은 다른 구역만 볼 때도 보이고 놓을 수 있다
  const isVisible = (seat: SeatChoice) => zoneFilter === undefined || seat.zoneId === zoneFilter || stateOf(seat) === "selected";
  const reachable = seats.filter(({ seat }) => isVisible(seat) && stateOf(seat) !== "unavailable");
  const entrance = reachable.find(({ seat }) => seat.seatId === focusedSeatId) ?? reachable[0];

  function press(event: MouseEvent<HTMLDivElement>) {
    if (event.detail > 0 && wasDragged()) {
      return;
    }
    const byTouch = event.detail > 0 && touched();
    if (byTouch && viewport && viewport.scale * PITCH_PIXELS < TOUCHABLE_PITCH) {
      zoomTo(TOUCH_ZOOM_SCALE, event);
      return;
    }
    const seatId = Number((event.target as Element).closest<HTMLElement>("[data-seat-id]")?.dataset.seatId);
    const pressed = seats.find(({ seat }) => seat.seatId === seatId);
    if (pressed && isVisible(pressed.seat)) {
      setFocusedSeatId(seatId);
      onPress(pressed.seat);
    }
  }

  function moveFocus(event: KeyboardEvent<HTMLDivElement>) {
    if (!ARROWS.includes(event.key) || !entrance) {
      return;
    }
    event.preventDefault();
    const next = nearestSeat(reachable, entrance.center, event.key as Direction);
    if (next) {
      setFocusedSeatId(next.seat.seatId);
      reveal(next.center);
      layerRef.current?.querySelector<HTMLElement>(`[data-seat-id="${next.seat.seatId}"]`)?.focus({ preventScroll: true });
    }
  }

  const stageAt = stagePosition(stage, blocks);

  return (
    <div className="relative min-h-[280px] flex-1">
      {/* 누름은 좌석마다 받지 않고 여기서 한 번에 받는다. 좌석은 모두 button이라 키보드로도 눌린다 */}
      <div
        ref={frameRef}
        role="group"
        aria-label="좌석 배치도. 화살표 키로 옮기고 Enter 키로 고릅니다"
        onClick={press}
        onKeyDown={moveFocus}
        className="absolute inset-0 cursor-grab touch-none overflow-clip select-none active:cursor-grabbing"
      >
        <div
          ref={layerRef}
          className="absolute top-0 left-0 origin-top-left"
          style={{
            width: content.width,
            height: content.height,
            transform: viewport && `translate(${viewport.x}px, ${viewport.y}px) scale(${viewport.scale})`,
            visibility: viewport ? undefined : "hidden",
          }}
        >
          <Stage
            style={{
              position: "absolute",
              left: (stageAt.x - bounds.left) * PIXELS_PER_UNIT + PADDING,
              top: (stageAt.y - bounds.top) * PIXELS_PER_UNIT + PADDING,
              width: STAGE_SIZE.width * PIXELS_PER_UNIT,
              height: STAGE_SIZE.height * PIXELS_PER_UNIT,
            }}
          />
          {seats.map(({ seat, center, angleDegrees }) => (
            <PlacedSeat
              key={seat.seatId}
              seat={seat}
              zone={zonesById.get(seat.zoneId)}
              state={stateOf(seat)}
              center={center}
              angleDegrees={angleDegrees}
              dimmed={!isVisible(seat)}
              focusable={seat.seatId === entrance?.seat.seatId}
            />
          ))}
        </div>
      </div>
      <div className="absolute end-md bottom-sm flex gap-xs">
        <IconButton label="크게 보기" variant="secondary" icon={<Plus aria-hidden className="size-icon-lg" />} onClick={() => zoomBy(BUTTON_ZOOM)} />
        <IconButton label="작게 보기" variant="secondary" icon={<Minus aria-hidden className="size-icon-lg" />} onClick={() => zoomBy(1 / BUTTON_ZOOM)} />
      </div>
    </div>
  );
}

type PlacedSeatProps = {
  seat: SeatChoice;
  zone?: ZoneChoice;
  state: SeatState;
  center: Point;
  angleDegrees: number;
  dimmed: boolean;
  focusable: boolean;
};

function PlacedSeat({ seat, zone, state, center, angleDegrees, dimmed, focusable }: PlacedSeatProps) {
  const style = useMemo(
    () => ({ position: "absolute" as const, left: center.x - SEAT_PIXELS / 2, top: center.y - SEAT_PIXELS / 2 }),
    [center],
  );
  return (
    <Seat
      seatId={seat.seatId}
      state={state}
      attribute={seat.attribute}
      color={zone?.color ?? ""}
      label={`${zone?.name} ${formatWon(zone?.currentPrice ?? 0)}${ATTRIBUTE_NAMES[seat.attribute]}`}
      dimmed={dimmed}
      focusable={focusable}
      angleDegrees={angleDegrees}
      style={style}
    />
  );
}
