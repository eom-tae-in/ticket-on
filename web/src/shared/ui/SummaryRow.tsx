import type { ReactNode } from "react";

/** 이름과 값 한 줄. `dl` 안에서 쓴다 */
export function SummaryRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="flex items-start justify-between gap-md py-2xs text-body-medium">
      <dt className="text-text-secondary">{label}</dt>
      <dd className="shrink-0">{children}</dd>
    </div>
  );
}
