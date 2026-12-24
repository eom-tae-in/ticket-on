"use client";

import { Check } from "lucide-react";
import { useRef, useState, type KeyboardEvent, type MouseEvent } from "react";
import type { FloorPlan } from "@/shared/event/organizerEventApi";
import { classNames } from "@/shared/lib/classNames";
import { blockCenter, mapBounds, SEAT_PITCH, seatCenter, STAGE_SIZE, stagePosition } from "@/shared/seatmap/geometry";
import { nearestSeat, type Direction } from "@/shared/seatmap/nearestSeat";

/** 좌석 한 칸(20) 안에서 네모의 크기. Figma Seat 24px에 간격 6px */
const SEAT_SIZE = 16;
const CHECK_SIZE = 11;
/** 열 번호와 좌석 테두리를 둘 바깥 여백 */
const MARGIN = SEAT_PITCH;
/** 좌석 한 칸을 가장 크게 그리는 너비(px) */
const LARGEST_PITCH = 30;
/** 고를 때 좌석 한 칸의 가장 작은 너비(px). 이보다 좁으면 옆으로 민다 */
const PICKABLE_PITCH = 24;

type InvitationSeatMapProps = {
  plan: FloorPlan;
  /** 초대에 쓸 수 있는 좌석 */
  usableSeats: ReadonlySet<number>;
  selectedSeats: ReadonlySet<number>;
  /** 있으면 눌러서 고른다. 없으면 보기만 한다 */
  onToggle?: (seatId: number) => void;
};

/** 초대할 자리를 보이는 배치도. 관객 화면과 같은 색이고, 쓸 수 없는 자리는 회색이다 */
export function InvitationSeatMap({ plan, usableSeats, selectedSeats, onToggle }: InvitationSeatMapProps) {
  const svgRef = useRef<SVGSVGElement>(null);
  const [focusedSeatId, setFocusedSeatId] = useState<number>();
  const zones = new Map(plan.zones.map((zone) => [zone.zoneId, zone]));
  const stage = stagePosition(plan.stagePosition, plan.blocks);
  const bounds = mapBounds(plan.stagePosition, plan.blocks);
  const width = bounds.right - bounds.left + 2 * MARGIN;
  const height = bounds.bottom - bounds.top + 2 * MARGIN;
  const seats = plan.blocks.flatMap((block) =>
    block.seats
      .filter(({ active }) => active)
      .map((seat) => ({
        ...seat,
        center: seatCenter(block, seat.row, seat.number),
        label: [seat.zoneId && zones.get(seat.zoneId)?.name, plan.blocks.length > 1 && block.name, `${seat.row}열 ${seat.number}번`]
          .filter(Boolean)
          .join(" "),
      })),
  );
  const pickable = onToggle ? seats.filter(({ seatId }) => usableSeats.has(seatId)) : [];
  const entrance = pickable.find(({ seatId }) => seatId === focusedSeatId) ?? pickable[0];

  function press(event: MouseEvent) {
    const seatId = Number(event.target instanceof Element && event.target.closest("[data-seat]")?.getAttribute("data-seat"));
    if (onToggle && usableSeats.has(seatId)) {
      setFocusedSeatId(seatId);
      onToggle(seatId);
    }
  }

  function pressKey(event: KeyboardEvent) {
    if (!onToggle || !entrance) {
      return;
    }
    if (event.key === " " || event.key === "Enter") {
      event.preventDefault();
      onToggle(entrance.seatId);
    } else if (event.key.startsWith("Arrow")) {
      event.preventDefault();
      const next = nearestSeat(pickable, entrance.center, event.key as Direction);
      if (next) {
        setFocusedSeatId(next.seatId);
        svgRef.current?.querySelector<SVGElement>(`[data-seat="${next.seatId}"]`)?.focus();
      }
    }
  }

  return (
    <div className="max-h-[60dvh] overflow-auto">
      <svg
        ref={svgRef}
        role="group"
        aria-label={onToggle ? "좌석 배치도. 화살표 키로 옮기고 Enter 키로 고릅니다" : "좌석 배치도"}
        viewBox={`${bounds.left - MARGIN} ${bounds.top - MARGIN} ${width} ${height}`}
        onClick={press}
        onKeyDown={pressKey}
        className="mx-auto block w-full select-none"
        style={{
          maxWidth: (width / SEAT_PITCH) * LARGEST_PITCH,
          minWidth: onToggle && (width / SEAT_PITCH) * PICKABLE_PITCH,
        }}
      >
        <rect x={stage.x} y={stage.y} width={STAGE_SIZE.width} height={STAGE_SIZE.height} rx={5} className="fill-seat-stage" />
        <SvgText x={stage.x + STAGE_SIZE.width / 2} y={stage.y + STAGE_SIZE.height / 2}>
          무대
        </SvgText>
        {plan.blocks.map((block) => (
          <g key={block.blockId} transform={`rotate(${block.angleDegrees} ${blockCenter(block).x} ${blockCenter(block).y})`}>
            {Array.from({ length: block.rows }, (_, index) => (
              <SvgText key={index} x={block.position.x - SEAT_PITCH / 2} y={block.position.y + (index + 0.5) * SEAT_PITCH}>
                {index + 1}
              </SvgText>
            ))}
          </g>
        ))}
        {seats.map(({ seatId, center: { x, y }, zoneId, label }) => {
          const selected = selectedSeats.has(seatId);
          const usable = usableSeats.has(seatId);
          return (
            <g
              key={seatId}
              data-seat={seatId}
              {...(onToggle && usable
                ? { role: "checkbox", "aria-checked": selected, "aria-label": label, tabIndex: seatId === entrance?.seatId ? 0 : -1 }
                : { "aria-hidden": true })}
              className={classNames(onToggle && usable && "cursor-pointer outline-offset-1")}
            >
              <rect
                x={x - SEAT_SIZE / 2}
                y={y - SEAT_SIZE / 2}
                width={SEAT_SIZE}
                height={SEAT_SIZE}
                rx={3.5}
                className={selected ? "fill-seat-selected" : usable ? undefined : "fill-seat-unavailable"}
                // 구역 색은 서버에 저장된 값이다
                style={!selected && usable && zoneId ? { fill: zones.get(zoneId)?.color } : undefined}
              />
              {selected && (
                <Check
                  aria-hidden
                  x={x - CHECK_SIZE / 2}
                  y={y - CHECK_SIZE / 2}
                  width={CHECK_SIZE}
                  height={CHECK_SIZE}
                  className="text-seat-on-selected"
                />
              )}
            </g>
          );
        })}
      </svg>
    </div>
  );
}

function SvgText({ x, y, children }: { x: number; y: number; children: string | number }) {
  return (
    <text x={x} y={y} textAnchor="middle" dominantBaseline="central" fontSize={8} className="pointer-events-none fill-text-secondary">
      {children}
    </text>
  );
}
