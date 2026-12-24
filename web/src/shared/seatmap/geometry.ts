/**
 * 좌석 배치도의 좌표. 배치도 에디터와 관객의 좌석 선택이 같은 자리에 그리도록 여기서만 계산한다.
 * 기준은 서버의 SeatingTemplate과 같다 — 블록의 위치는 돌리기 전의 왼쪽 위 모서리, 각도는 블록 한가운데를 축으로 시계 방향, 1열이 위쪽(무대 쪽)이다.
 */

export type Point = { x: number; y: number };
export type Rectangle = { left: number; top: number; right: number; bottom: number };

export type BlockPlacement = {
  position: Point;
  angleDegrees: number;
  rows: number;
  columns: number;
};

/** 좌석 한 칸의 가로 · 세로 */
export const SEAT_PITCH = 20;

/** 무대의 크기. 위치는 블록처럼 왼쪽 위 모서리다 */
export const STAGE_SIZE = { width: 188, height: 22 };

/** 무대 자리를 정하지 않았을 때 맨 앞 좌석과 띄우는 거리 */
const STAGE_GAP = 2 * SEAT_PITCH;

/** 블록 한가운데 */
export function blockCenter({ position, rows, columns }: BlockPlacement): Point {
  return { x: position.x + (columns * SEAT_PITCH) / 2, y: position.y + (rows * SEAT_PITCH) / 2 };
}

/** 좌석 한가운데. 가로줄과 칸은 1부터 센다 */
export function seatCenter(block: BlockPlacement, row: number, column: number): Point {
  const unrotated = {
    x: block.position.x + (column - 0.5) * SEAT_PITCH,
    y: block.position.y + (row - 0.5) * SEAT_PITCH,
  };
  return rotate(unrotated, blockCenter(block), block.angleDegrees);
}

/** 돌린 블록을 감싸는 네모 */
export function blockBounds(block: BlockPlacement): Rectangle {
  const { x, y } = block.position;
  const right = x + block.columns * SEAT_PITCH;
  const bottom = y + block.rows * SEAT_PITCH;
  const corners = [
    { x, y },
    { x: right, y },
    { x, y: bottom },
    { x: right, y: bottom },
  ].map((corner) => rotate(corner, blockCenter(block), block.angleDegrees));
  return {
    left: Math.min(...corners.map((corner) => corner.x)),
    top: Math.min(...corners.map((corner) => corner.y)),
    right: Math.max(...corners.map((corner) => corner.x)),
    bottom: Math.max(...corners.map((corner) => corner.y)),
  };
}

/** 무대의 왼쪽 위. 정하지 않았으면 블록들의 가운데 위에 둔다 */
export function stagePosition(stage: Point | null | undefined, blocks: readonly BlockPlacement[]): Point {
  if (stage) {
    return stage;
  }
  const bounds = union(blocks.map(blockBounds));
  return { x: (bounds.left + bounds.right - STAGE_SIZE.width) / 2, y: bounds.top - STAGE_GAP - STAGE_SIZE.height };
}

/** 무대와 모든 블록을 감싸는 네모 */
export function mapBounds(stage: Point | null | undefined, blocks: readonly BlockPlacement[]): Rectangle {
  const { x, y } = stagePosition(stage, blocks);
  return union([...blocks.map(blockBounds), { left: x, top: y, right: x + STAGE_SIZE.width, bottom: y + STAGE_SIZE.height }]);
}

function union(rectangles: readonly Rectangle[]): Rectangle {
  if (rectangles.length === 0) {
    return { left: 0, top: 0, right: 0, bottom: 0 };
  }
  return {
    left: Math.min(...rectangles.map((each) => each.left)),
    top: Math.min(...rectangles.map((each) => each.top)),
    right: Math.max(...rectangles.map((each) => each.right)),
    bottom: Math.max(...rectangles.map((each) => each.bottom)),
  };
}

function rotate(point: Point, center: Point, degrees: number): Point {
  if (degrees === 0) {
    return point;
  }
  const radians = (degrees * Math.PI) / 180;
  const [dx, dy] = [point.x - center.x, point.y - center.y];
  return {
    x: center.x + dx * Math.cos(radians) - dy * Math.sin(radians),
    y: center.y + dx * Math.sin(radians) + dy * Math.cos(radians),
  };
}
