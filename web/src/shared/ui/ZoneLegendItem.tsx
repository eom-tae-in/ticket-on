import type { ReactNode } from "react";

type ZoneLegendItemProps = {
  /** 주최자가 고른 구역 색(#RRGGBB) */
  color: string;
  name: string;
  /** 가격이나 잔여 */
  children?: ReactNode;
};

/** Figma Zone Legend Item — 구역 색과 이름, 가격 */
export function ZoneLegendItem({ color, name, children }: ZoneLegendItemProps) {
  return (
    <span className="inline-flex flex-wrap items-center gap-x-xs text-body-medium text-text-secondary">
      <span aria-hidden className="size-[14px] shrink-0 rounded-xs" style={{ backgroundColor: color }} />
      <span className="text-label-medium text-text-primary">{name}</span>
      {children}
    </span>
  );
}
