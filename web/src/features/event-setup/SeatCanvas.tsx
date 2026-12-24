"use client";

import { Accessibility, EyeOff, Lock } from "lucide-react";
import { useRef, useState, type KeyboardEvent, type PointerEvent, type ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";
import { blockBounds, blockCenter, mapBounds, SEAT_PITCH, seatCenter, STAGE_SIZE, stagePosition } from "@/shared/seatmap/geometry";
import type { FloorPlan, Point, Seat, SeatBlock } from "./eventSetupApi";
import { SNAP, snap } from "./seatEditorState";

/** 좌석 한 칸(20) 안에서 네모의 크기. Figma Editor Seat 24px에 간격 8px */
const SEAT_SIZE = 15;
const SEAT_RADIUS = 2.5;
/** 고른 좌석을 두르는 테두리. 구역 색과 섞여 보이지 않게 좌석과 띄운다 */
const RING_SIZE = 18.5;
const ICON_SIZE = 10;
/** 이만큼 움직여야 끌기로 본다 */
const DRAG_THRESHOLD = 4;
/** 블록 이름과 열 번호, 옮길 여유를 둘 바깥 여백 */
export const CANVAS_MARGIN = 50;

type Drag =
  | { kind: "select"; start: Point; end: Point; additive: boolean; seatId?: number }
  | { kind: "block"; blockId: number; grabbed: Point; from: Point; to: Point }
  | { kind: "stage"; grabbed: Point; from: Point; to: Point };

export type SeatCanvasProps = {
  plan: FloorPlan;
  /** 화면 픽셀 / 배치도 길이 */
  scale: number;
  selectedSeats: ReadonlySet<number>;
  /** 판매 제외한 좌석(관계자석) */
  excludedSeats: ReadonlySet<number>;
  onSelectSeats: (seatIds: ReadonlySet<number>) => void;
  /** 블록과 무대 옮기기. 없으면 좌석만 고른다 */
  layout?: LayoutEditing;
};

type LayoutEditing = {
  selectedBlockId?: number;
  onSelectBlock: (blockId: number) => void;
  onMoveBlock: (blockId: number, position: Point) => void;
  onMoveStage: (position: Point) => void;
};

/**
 * 배치도 그림. 좌석은 눌러서 고르고, 마우스로는 빈 곳에서 끌어 여러 개를 한꺼번에 고른다. 블록은 이름을, 무대는 무대를 끌어 옮긴다.
 * 손가락으로 끌면 화면이 움직인다. 화살표 키로도 좌석을 오가고 블록과 무대를 옮긴다.
 */
export function SeatCanvas({
  plan,
  scale,
  selectedSeats,
  excludedSeats,
  onSelectSeats,
  layout,
}: SeatCanvasProps) {
  const svgRef = useRef<SVGSVGElement>(null);
  const [drag, setDrag] = useState<Drag>();
  const stage = stagePosition(plan.stagePosition, plan.blocks);
  const bounds = mapBounds(plan.stagePosition, plan.blocks);
  const view = {
    x: bounds.left - CANVAS_MARGIN,
    y: bounds.top - CANVAS_MARGIN,
    width: bounds.right - bounds.left + CANVAS_MARGIN * 2,
    height: bounds.bottom - bounds.top + CANVAS_MARGIN * 2,
  };

  function pointOf(event: PointerEvent): Point {
    const box = svgRef.current?.getBoundingClientRect();
    return { x: view.x + (event.clientX - (box?.left ?? 0)) / scale, y: view.y + (event.clientY - (box?.top ?? 0)) / scale };
  }

  function startSelecting(event: PointerEvent<SVGSVGElement>) {
    if (event.button !== 0) {
      return;
    }
    const point = pointOf(event);
    const seat = event.target instanceof Element ? event.target.closest("[data-seat]")?.getAttribute("data-seat") : undefined;
    setDrag({ kind: "select", start: point, end: point, additive: event.shiftKey, seatId: seat ? Number(seat) : undefined });
    if (event.pointerType === "mouse") {
      event.currentTarget.setPointerCapture(event.pointerId);
    }
  }

  function grab(event: PointerEvent, moving: { kind: "block"; blockId: number } | { kind: "stage" }, from: Point) {
    if (event.button !== 0) {
      return;
    }
    event.stopPropagation();
    svgRef.current?.setPointerCapture(event.pointerId);
    if (moving.kind === "block") {
      layout?.onSelectBlock(moving.blockId);
    }
    setDrag({ ...moving, grabbed: pointOf(event), from, to: from });
  }

  function continueDrag(event: PointerEvent) {
    if (!drag) {
      return;
    }
    const point = pointOf(event);
    if (drag.kind === "select") {
      if (event.pointerType === "mouse") {
        setDrag({ ...drag, end: point });
      }
    } else {
      setDrag({ ...drag, to: snap({ x: drag.from.x + point.x - drag.grabbed.x, y: drag.from.y + point.y - drag.grabbed.y }) });
    }
  }

  function finishDrag() {
    if (!drag) {
      return;
    }
    setDrag(undefined);
    if (drag.kind === "select") {
      finishSelecting(drag);
    } else if (drag.to.x !== drag.from.x || drag.to.y !== drag.from.y) {
      if (drag.kind === "block") {
        layout?.onMoveBlock(drag.blockId, drag.to);
      } else {
        layout?.onMoveStage(drag.to);
      }
    }
  }

  function finishSelecting({ start, end, additive, seatId }: Extract<Drag, { kind: "select" }>) {
    if (isDragged(start, end, scale)) {
      const area = areaOf(start, end);
      const inside = plan.blocks.flatMap((block) =>
        block.seats.filter((seat) => contains(area, seatCenter(block, seat.row, seat.number))).map((seat) => seat.seatId),
      );
      onSelectSeats(new Set(additive ? [...selectedSeats, ...inside] : inside));
    } else if (seatId !== undefined) {
      toggle(seatId);
    } else if (!additive) {
      onSelectSeats(new Set());
    }
  }

  function toggle(seatId: number) {
    const next = new Set(selectedSeats);
    if (!next.delete(seatId)) {
      next.add(seatId);
    }
    onSelectSeats(next);
  }

  function moveByKey(event: KeyboardEvent, from: Point, move: (position: Point) => void) {
    const step = ARROWS[event.key];
    if (step) {
      event.preventDefault();
      move({ x: from.x + step.x * SNAP, y: from.y + step.y * SNAP });
    }
  }

  const stageAt = drag?.kind === "stage" ? drag.to : stage;

  return (
    <svg
      ref={svgRef}
      role="group"
      aria-label="좌석 배치도"
      width={view.width * scale}
      height={view.height * scale}
      viewBox={`${view.x} ${view.y} ${view.width} ${view.height}`}
      onPointerDown={startSelecting}
      onPointerMove={continueDrag}
      onPointerUp={finishDrag}
      onPointerCancel={() => setDrag(undefined)}
      className="block select-none"
    >
      <g
        {...(layout && {
          role: "button",
          tabIndex: 0,
          "aria-label": "무대. 화살표 키로 옮깁니다",
          onPointerDown: (event: PointerEvent) => grab(event, { kind: "stage" }, stage),
          onKeyDown: (event: KeyboardEvent) => moveByKey(event, stage, layout.onMoveStage),
          className: "cursor-move touch-none",
        })}
      >
        <rect x={stageAt.x} y={stageAt.y} width={STAGE_SIZE.width} height={STAGE_SIZE.height} rx={5} className="fill-seat-stage" />
        <CenteredText x={stageAt.x + STAGE_SIZE.width / 2} y={stageAt.y + STAGE_SIZE.height / 2} className="fill-text-secondary">
          무대
        </CenteredText>
      </g>
      {plan.blocks.map((block) => (
        <Block
          key={block.blockId}
          block={drag?.kind === "block" && drag.blockId === block.blockId ? { ...block, position: drag.to } : block}
          zoneColors={new Map(plan.zones.map(({ zoneId, color }) => [zoneId, color]))}
          selectedSeats={selectedSeats}
          excludedSeats={excludedSeats}
          selected={block.blockId === layout?.selectedBlockId}
          handle={
            layout && {
              onPointerDown: (event) => grab(event, { kind: "block", blockId: block.blockId }, block.position),
              onKeyDown: (event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  layout.onSelectBlock(block.blockId);
                } else {
                  moveByKey(event, block.position, (position) => layout.onMoveBlock(block.blockId, position));
                }
              },
            }
          }
          onToggle={toggle}
          onSelectRow={(row, additive) => {
            const ofRow = block.seats.filter((seat) => seat.row === row).map(({ seatId }) => seatId);
            onSelectSeats(new Set(additive ? [...selectedSeats, ...ofRow] : ofRow));
          }}
        />
      ))}
      {drag?.kind === "select" && isDragged(drag.start, drag.end, scale) && (
        <rect {...areaOf(drag.start, drag.end)} className="fill-bg-brand/10 stroke-border-brand" strokeWidth={1 / scale} />
      )}
    </svg>
  );
}

const ARROWS: Record<string, Point> = {
  ArrowLeft: { x: -1, y: 0 },
  ArrowRight: { x: 1, y: 0 },
  ArrowUp: { x: 0, y: -1 },
  ArrowDown: { x: 0, y: 1 },
};

type BlockProps = {
  block: SeatBlock;
  zoneColors: ReadonlyMap<number, string>;
  selectedSeats: ReadonlySet<number>;
  excludedSeats: ReadonlySet<number>;
  selected: boolean;
  /** 이름을 끌거나 화살표 키로 블록을 옮긴다 */
  handle?: { onPointerDown: (event: PointerEvent) => void; onKeyDown: (event: KeyboardEvent) => void };
  onToggle: (seatId: number) => void;
  onSelectRow: (row: number, additive: boolean) => void;
};

function Block({ block, zoneColors, selectedSeats, excludedSeats, selected, handle, onToggle, onSelectRow }: BlockProps) {
  const [focusedSeatId, setFocusedSeatId] = useState(block.seats[0]?.seatId);
  const ref = useRef<SVGGElement>(null);
  const center = blockCenter(block);
  const { x, y } = block.position;
  const width = block.columns * SEAT_PITCH;
  const bounds = blockBounds(block);
  const labelCenter = { x: (bounds.left + bounds.right) / 2, y: bounds.top - 14 };
  const labelWidth = Math.min(Math.max(width, 40), 80);

  function moveFocus(event: KeyboardEvent, seat: Seat) {
    if (event.key === " " || event.key === "Enter") {
      event.preventDefault();
      onToggle(seat.seatId);
      return;
    }
    const step = ARROWS[event.key];
    const next = step && block.seats.find(({ row, number }) => row === seat.row + step.y && number === seat.number + step.x);
    if (next) {
      event.preventDefault();
      setFocusedSeatId(next.seatId);
      ref.current?.querySelector<SVGElement>(`[data-seat="${next.seatId}"]`)?.focus();
    }
  }

  return (
    <g ref={ref} aria-label={`${block.name} 블록`} role="group">
      {selected && (
        <rect
          x={bounds.left - 4}
          y={bounds.top - 4}
          width={bounds.right - bounds.left + 8}
          height={bounds.bottom - bounds.top + 8}
          rx={4}
          strokeDasharray="4 3"
          className="fill-none stroke-border-brand"
        />
      )}
      <g transform={`rotate(${block.angleDegrees} ${center.x} ${center.y})`}>
        {Array.from({ length: block.rows }, (_, index) => {
          const row = index + 1;
          return (
            <g
              key={row}
              role="button"
              tabIndex={-1}
              aria-label={`${block.name} ${row}열 고르기`}
              onPointerDown={(event) => event.stopPropagation()}
              onClick={(event) => onSelectRow(row, event.shiftKey)}
              className="cursor-pointer"
            >
              <rect x={x - SEAT_PITCH} y={y + index * SEAT_PITCH} width={SEAT_PITCH} height={SEAT_PITCH} className="fill-transparent" />
              <CenteredText x={x - SEAT_PITCH / 2} y={y + (index + 0.5) * SEAT_PITCH} className="fill-text-tertiary">
                {row}
              </CenteredText>
            </g>
          );
        })}
        {block.seats.map((seat) => (
          <SeatShape
            key={seat.seatId}
            seat={seat}
            x={x + (seat.number - 0.5) * SEAT_PITCH}
            y={y + (seat.row - 0.5) * SEAT_PITCH}
            label={`${block.name} ${seat.row}열 ${seat.number}번`}
            color={seat.zoneId ? zoneColors.get(seat.zoneId) : undefined}
            selected={selectedSeats.has(seat.seatId)}
            excluded={excludedSeats.has(seat.seatId)}
            tabIndex={seat.seatId === focusedSeatId ? 0 : -1}
            onKeyDown={(event) => moveFocus(event, seat)}
          />
        ))}
      </g>
      <g
        {...(handle && {
          ...handle,
          role: "button",
          tabIndex: 0,
          "aria-label": `${block.name} 블록. 누르면 고르고 화살표 키로 옮깁니다`,
          "aria-pressed": selected,
          className: "cursor-move touch-none",
        })}
      >
        <rect
          x={labelCenter.x - labelWidth / 2}
          y={labelCenter.y - 8}
          width={labelWidth}
          height={16}
          rx={4}
          className={classNames("stroke-border-default", selected ? "fill-bg-brand-subtle" : "fill-bg-surface")}
        />
        <CenteredText {...labelCenter} className={selected ? "fill-text-brand" : "fill-text-secondary"}>
          {block.name}
        </CenteredText>
      </g>
    </g>
  );
}

type SeatShapeProps = {
  seat: Seat;
  x: number;
  y: number;
  label: string;
  /** 구역의 색. 배정하지 않았으면 없다 */
  color?: string;
  selected: boolean;
  /** 판매 제외한 좌석 */
  excluded: boolean;
  tabIndex: number;
  onKeyDown: (event: KeyboardEvent) => void;
};

/** Figma Editor Seat — 구역 색으로 칠하고, 지운 자리는 점선으로 남긴다. 관계자석은 자물쇠로 알린다 */
function SeatShape({ seat, x, y, label, color, selected, excluded, tabIndex, onKeyDown }: SeatShapeProps) {
  const Icon = excluded ? Lock : seat.attribute === "WHEELCHAIR" ? Accessibility : seat.attribute === "RESTRICTED_VIEW" ? EyeOff : undefined;
  const state = [
    !seat.active && "지운 자리",
    excluded && "관계자석",
    seat.attribute === "WHEELCHAIR" && "휠체어석",
    seat.attribute === "RESTRICTED_VIEW" && "시야 제한석",
  ];

  return (
    <g
      data-seat={seat.seatId}
      role="checkbox"
      aria-checked={selected}
      aria-label={[label, ...state].filter(Boolean).join(", ")}
      tabIndex={tabIndex}
      onKeyDown={onKeyDown}
      className="cursor-pointer outline-offset-1"
    >
      <rect
        x={x - SEAT_SIZE / 2}
        y={y - SEAT_SIZE / 2}
        width={SEAT_SIZE}
        height={SEAT_SIZE}
        rx={SEAT_RADIUS}
        style={seat.active && color ? { fill: color } : undefined}
        strokeDasharray={seat.active ? undefined : "2 1.5"}
        className={seat.active && color ? "stroke-transparent" : "fill-bg-surface stroke-border-strong"}
      />
      {selected && (
        <rect
          x={x - RING_SIZE / 2}
          y={y - RING_SIZE / 2}
          width={RING_SIZE}
          height={RING_SIZE}
          rx={SEAT_RADIUS + 1.5}
          strokeWidth={1.5}
          className="fill-none stroke-border-brand"
        />
      )}
      {seat.active && Icon && (
        <Icon
          aria-hidden
          x={x - ICON_SIZE / 2}
          y={y - ICON_SIZE / 2}
          width={ICON_SIZE}
          height={ICON_SIZE}
          className={color ? "text-icon-on-brand" : "text-icon-primary"}
        />
      )}
    </g>
  );
}

function CenteredText({ x, y, className, children }: Point & { className: string; children: ReactNode }) {
  return (
    <text x={x} y={y} textAnchor="middle" dominantBaseline="central" fontSize={8} className={classNames("pointer-events-none", className)}>
      {children}
    </text>
  );
}

function isDragged(start: Point, end: Point, scale: number): boolean {
  return Math.max(Math.abs(end.x - start.x), Math.abs(end.y - start.y)) * scale > DRAG_THRESHOLD;
}

function areaOf(start: Point, end: Point) {
  return {
    x: Math.min(start.x, end.x),
    y: Math.min(start.y, end.y),
    width: Math.abs(end.x - start.x),
    height: Math.abs(end.y - start.y),
  };
}

function contains(area: ReturnType<typeof areaOf>, { x, y }: Point): boolean {
  return x >= area.x && x <= area.x + area.width && y >= area.y && y <= area.y + area.height;
}
