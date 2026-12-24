"use client";

import { useEffect, useEffectEvent, useRef, useState } from "react";
import type { Point } from "@/shared/seatmap/geometry";
import { fit, keepInside, zoomAt, type Size, type Viewport } from "@/shared/seatmap/viewport";

/** 처음 보일 때 이보다 키우지 않는다 */
const INITIAL_MAX_SCALE = 1;
const MAX_SCALE = 2.5;
/** 이만큼 움직이면 누른 것이 아니라 끈 것이다(px) */
const DRAG_THRESHOLD = 8;
const REVEAL_MARGIN = 40;
const WHEEL_SPEED = 0.01;

/** 끌어서 옮기고 두 손가락(또는 Ctrl + 휠)으로 키우는 창 */
export function usePanZoom(content: Size) {
  const frameRef = useRef<HTMLDivElement>(null);
  const [frame, setFrame] = useState<Size>();
  /** 관객이 움직인 창. 아직 움직이지 않았으면 전체가 보이게 맞춘다 */
  const [moved, setMoved] = useState<Viewport>();
  const pointers = useRef(new Map<number, Point>());
  const start = useRef<Point>(undefined);
  const dragged = useRef(false);
  const lastPointerType = useRef("");

  const whole = frame && fit(content, frame, INITIAL_MAX_SCALE);
  const viewport = frame && (moved ? keepInside(moved, content, frame) : whole);

  function change(next: (current: Viewport) => Viewport) {
    if (frame && whole) {
      setMoved((current) => keepInside(next(current ? keepInside(current, content, frame) : whole), content, frame));
    }
  }

  function zoomAround(factorOrScale: (scale: number) => number, point: Point) {
    change((current) => zoomAt(current, Math.min(MAX_SCALE, Math.max(whole!.scale, factorOrScale(current.scale))), point));
  }

  function pointIn(event: { clientX: number; clientY: number }): Point {
    const { left, top } = frameRef.current!.getBoundingClientRect();
    return { x: event.clientX - left, y: event.clientY - top };
  }

  const onResize = useEffectEvent((width: number, height: number) => setFrame({ width, height }));

  const onPointerDown = useEffectEvent((event: PointerEvent) => {
    if (pointers.current.size === 0) {
      dragged.current = false;
      start.current = pointIn(event);
    }
    lastPointerType.current = event.pointerType;
    pointers.current.set(event.pointerId, pointIn(event));
  });

  const onPointerMove = useEffectEvent((event: PointerEvent) => {
    const previous = pointers.current.get(event.pointerId);
    if (!previous) {
      return;
    }
    const point = pointIn(event);
    if (!dragged.current && pointers.current.size === 1 && distance(start.current!, point) < DRAG_THRESHOLD) {
      return;
    }
    if (!dragged.current) {
      dragged.current = true;
      // 창 밖으로 나가도 이어서 끌린다. 처음부터 붙잡으면 좌석이 눌리지 않는다
      frameRef.current!.setPointerCapture(event.pointerId);
    }
    const other = [...pointers.current].find(([id]) => id !== event.pointerId)?.[1];
    pointers.current.set(event.pointerId, point);
    if (other) {
      const factor = distance(point, other) / Math.max(1, distance(previous, other));
      const [center, previousCenter] = [middle(point, other), middle(previous, other)];
      zoomAround((scale) => scale * factor, previousCenter);
      change((current) => ({ ...current, x: current.x + center.x - previousCenter.x, y: current.y + center.y - previousCenter.y }));
    } else {
      change((current) => ({ ...current, x: current.x + point.x - previous.x, y: current.y + point.y - previous.y }));
    }
  });

  const onPointerEnd = useEffectEvent((event: PointerEvent) => {
    pointers.current.delete(event.pointerId);
  });

  const onWheel = useEffectEvent((event: WheelEvent) => {
    // 그냥 굴리면 화면이 스크롤된다. 노트북의 두 손가락 벌리기도 Ctrl + 휠로 온다
    if (event.ctrlKey || event.metaKey) {
      event.preventDefault();
      zoomAround((scale) => scale * Math.exp(-event.deltaY * WHEEL_SPEED), pointIn(event));
    }
  });

  useEffect(() => {
    const element = frameRef.current!;
    const observer = new ResizeObserver(([entry]) => onResize(entry.contentRect.width, entry.contentRect.height));
    observer.observe(element);
    const listeners = new AbortController();
    const { signal } = listeners;
    element.addEventListener("pointerdown", (event) => onPointerDown(event), { signal });
    element.addEventListener("wheel", (event) => onWheel(event), { signal, passive: false });
    window.addEventListener("pointermove", (event) => onPointerMove(event), { signal });
    window.addEventListener("pointerup", (event) => onPointerEnd(event), { signal });
    window.addEventListener("pointercancel", (event) => onPointerEnd(event), { signal });
    return () => {
      observer.disconnect();
      listeners.abort();
    };
  }, []);

  return {
    frameRef,
    viewport,
    /** 창 가운데를 붙잡고 키우거나 줄인다 */
    zoomBy: (factor: number) => frame && zoomAround((scale) => scale * factor, { x: frame.width / 2, y: frame.height / 2 }),
    /** 누른 자리를 붙잡고 이 배율로 바꾼다 */
    zoomTo: (scale: number, at: { clientX: number; clientY: number }) => zoomAround(() => scale, pointIn(at)),
    /** 배치도의 이 자리(배율 1의 px)가 보이게 옮긴다 */
    reveal: ({ x, y }: Point) =>
      frame &&
      change((current) => ({
        ...current,
        x: revealAxis(current.x, x * current.scale, frame.width),
        y: revealAxis(current.y, y * current.scale, frame.height),
      })),
    /** 방금 끝난 움직임이 누름이 아니라 끌기였는지 */
    wasDragged: () => dragged.current,
    /** 마지막으로 마우스가 아닌 손가락이나 펜으로 눌렀는지 */
    touched: () => lastPointerType.current !== "mouse",
  };
}

function revealAxis(offset: number, position: number, length: number): number {
  return Math.min(length - REVEAL_MARGIN, Math.max(REVEAL_MARGIN, offset + position)) - position;
}

function distance(a: Point, b: Point): number {
  return Math.hypot(a.x - b.x, a.y - b.y);
}

function middle(a: Point, b: Point): Point {
  return { x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 };
}
