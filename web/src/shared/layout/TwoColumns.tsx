import type { ReactNode } from "react";

/** 왼쪽에 볼 내용, 오른쪽에 할 일. 좁은 화면에서는 아래로 이어진다 */
export function TwoColumns({ main, side }: { main: ReactNode; side: ReactNode }) {
  return (
    <div className="flex flex-col items-start gap-xl lg:flex-row">
      <div className="w-full min-w-0 lg:flex-1">{main}</div>
      <div className="w-full shrink-0 lg:w-[320px] xl:w-[400px]">{side}</div>
    </div>
  );
}
