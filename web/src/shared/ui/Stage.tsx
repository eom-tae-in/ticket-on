import type { CSSProperties } from "react";

/** Figma Stage — 배치도의 무대. 자리와 크기는 배치도가 정한다 */
export function Stage({ style }: { style?: CSSProperties }) {
  return (
    <div
      style={style}
      className="flex items-center justify-center rounded-t-xs rounded-b-lg bg-seat-stage text-label-medium text-text-secondary"
    >
      무대
    </div>
  );
}
