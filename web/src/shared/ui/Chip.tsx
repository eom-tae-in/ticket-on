import { Check } from "lucide-react";
import Link from "next/link";
import type { ComponentProps, ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

// 그림은 36px이지만 누르는 높이는 44px
const TOUCH_AREA = "group inline-flex h-control-md shrink-0 items-center";

type ChipProps = Omit<ComponentProps<"button">, "className" | "aria-pressed"> & { selected?: boolean };

/** Figma Chip — 거르기와 고르기. 고른 것은 색뿐 아니라 체크 그림으로도 알린다 */
export function Chip({ selected = false, disabled = false, type = "button", children, ...rest }: ChipProps) {
  return (
    <button {...rest} type={type} disabled={disabled} aria-pressed={selected} className={TOUCH_AREA}>
      <ChipFace selected={selected} disabled={disabled}>
        {children}
      </ChipFace>
    </button>
  );
}

type ChipLinkProps = Omit<ComponentProps<typeof Link>, "className" | "aria-current"> & { selected?: boolean };

/** 칩 모양의 링크 — 고른 것이 주소에 남는 거르기 */
export function ChipLink({ selected = false, children, ...rest }: ChipLinkProps) {
  return (
    <Link {...rest} aria-current={selected || undefined} className={TOUCH_AREA}>
      <ChipFace selected={selected}>{children}</ChipFace>
    </Link>
  );
}

function ChipFace({ selected, disabled = false, children }: { selected: boolean; disabled?: boolean; children: ReactNode }) {
  return (
    <span
      className={classNames(
        "inline-flex h-control-sm items-center gap-2xs rounded-full border px-sm text-label-medium whitespace-nowrap transition-colors",
        disabled
          ? "border-border-default bg-bg-disabled text-text-disabled"
          : selected
            ? "border-border-brand bg-bg-brand-subtle text-text-brand"
            : "border-border-strong bg-bg-surface text-text-secondary group-hover:bg-bg-subtle",
      )}
    >
      {selected && <Check aria-hidden className={classNames("size-icon-sm", disabled ? "text-icon-disabled" : "text-icon-brand")} />}
      {children}
    </span>
  );
}
