import type { ReactNode } from "react";

/** Figma Stat Card — 숫자 하나와 무엇을 센 것인지 */
export function StatCard({ label, value, caption, children }: { label: string; value: ReactNode; caption?: string; children?: ReactNode }) {
  return (
    <div className="flex min-w-0 flex-1 flex-col gap-2xs rounded-lg border border-border-default bg-bg-surface p-lg">
      <p className="text-label-medium text-text-secondary">{label}</p>
      <p className="text-display-medium text-text-primary tabular-nums">{value}</p>
      {caption && <p className="text-caption text-text-secondary">{caption}</p>}
      {children}
    </div>
  );
}
