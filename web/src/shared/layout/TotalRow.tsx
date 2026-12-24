import type { ReactNode } from "react";

/** 이름과 값이 이어지는 `dl`의 마지막 줄 — 합계 */
export function TotalRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="mt-xs flex items-center justify-between gap-md border-t border-border-default pt-sm text-text-primary">
      <dt className="text-label-large">{label}</dt>
      <dd className="shrink-0 text-heading-small">{children}</dd>
    </div>
  );
}
