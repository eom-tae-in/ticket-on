import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

export type BadgeTone = "neutral" | "brand" | "success" | "warning" | "danger" | "info";

const SUBTLE: Record<BadgeTone, string> = {
  neutral: "bg-bg-subtle text-text-secondary",
  brand: "bg-bg-brand-subtle text-text-brand",
  success: "bg-bg-success-subtle text-text-success",
  warning: "bg-bg-warning-subtle text-text-warning",
  danger: "bg-bg-danger-subtle text-text-danger",
  info: "bg-bg-info-subtle text-text-info",
};

const STRONG: Record<BadgeTone, string> = {
  neutral: "bg-bg-inverse text-text-inverse",
  brand: "bg-bg-brand text-text-on-brand",
  success: "bg-bg-success text-text-on-success",
  warning: "bg-bg-warning text-text-on-warning",
  danger: "bg-bg-danger text-text-on-danger",
  info: "bg-bg-info text-text-on-info",
};

type BadgeProps = {
  tone?: BadgeTone;
  emphasis?: "subtle" | "strong";
  children: ReactNode;
};

/** Figma Badge — 읽기만 하는 상태 표시. 누를 수 있으면 Chip */
export function Badge({ tone = "neutral", emphasis = "subtle", children }: BadgeProps) {
  return (
    <span
      className={classNames(
        "inline-flex h-icon-lg shrink-0 items-center rounded-xs px-xs text-label-small whitespace-nowrap",
        (emphasis === "strong" ? STRONG : SUBTLE)[tone],
      )}
    >
      {children}
    </span>
  );
}
