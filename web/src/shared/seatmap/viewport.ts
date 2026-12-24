import type { Point } from "./geometry";

export type Size = { width: number; height: number };

/** 배치도를 보는 창 — 배율과, 배치도의 왼쪽 위가 놓인 자리(px) */
export type Viewport = { scale: number; x: number; y: number };

/** 배치도 전체가 보이게 맞춘다. 작은 배치도를 maxScale보다 키우지는 않는다 */
export function fit(content: Size, frame: Size, maxScale: number): Viewport {
  const scale = Math.min(maxScale, frame.width / content.width, frame.height / content.height);
  return keepInside({ scale, x: 0, y: 0 }, content, frame);
}

/** 화면의 한 점을 붙잡은 채 배율을 바꾼다 */
export function zoomAt(viewport: Viewport, scale: number, point: Point): Viewport {
  const ratio = scale / viewport.scale;
  return { scale, x: point.x - (point.x - viewport.x) * ratio, y: point.y - (point.y - viewport.y) * ratio };
}

/** 배치도가 창 밖으로 사라지지 않게 한다. 창보다 작으면 가운데에 둔다 */
export function keepInside(viewport: Viewport, content: Size, frame: Size): Viewport {
  return {
    scale: viewport.scale,
    x: keepAxisInside(viewport.x, content.width * viewport.scale, frame.width),
    y: keepAxisInside(viewport.y, content.height * viewport.scale, frame.height),
  };
}

function keepAxisInside(offset: number, length: number, frameLength: number): number {
  return length <= frameLength ? (frameLength - length) / 2 : Math.min(0, Math.max(frameLength - length, offset));
}
