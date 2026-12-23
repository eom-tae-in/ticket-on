import { Check } from "lucide-react";
import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";

type ChipProps = Omit<ComponentProps<"button">, "className" | "aria-pressed"> & { selected?: boolean };

/** Figma Chip — 거르기와 고르기. 고른 것은 색뿐 아니라 체크 그림으로도 알린다 */
export function Chip({ selected = false, disabled, type = "button", children, ...rest }: ChipProps) {
  return (
    // 그림은 36px이지만 누르는 높이는 44px
    <button {...rest} type={type} disabled={disabled} aria-pressed={selected} className="group inline-flex h-control-md shrink-0 items-center">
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
    </button>
  );
}
