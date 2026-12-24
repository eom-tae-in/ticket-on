import type { ReactNode } from "react";

/** 회색 바탕에 이름과 값을 모은 상자. 안에는 SummaryRow를 둔다 */
export function FactBox({ children }: { children: ReactNode }) {
  return <dl className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md text-text-primary">{children}</dl>;
}
