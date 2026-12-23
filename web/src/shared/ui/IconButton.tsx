import type { ComponentProps, ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

type IconButtonProps = Omit<ComponentProps<"button">, "className" | "children" | "aria-label"> & {
  /** 화면을 읽어 주는 도구가 읽을 이름 */
  label: string;
  /** medium이면 size-icon-lg, small이면 size-icon-md 그림. 색은 버튼을 따른다 */
  icon: ReactNode;
  variant?: "primary" | "secondary" | "tertiary";
  /** small은 데스크톱 표 안에서만. 손가락으로 누르기에는 작다 */
  size?: "medium" | "small";
};

const VARIANTS = {
  primary: "bg-bg-brand text-icon-on-brand hover:bg-bg-brand-hover active:bg-bg-brand-pressed",
  secondary: "bg-bg-neutral text-icon-primary hover:bg-bg-neutral-hover active:bg-bg-neutral-pressed",
  tertiary: "text-icon-primary hover:bg-bg-neutral active:bg-bg-neutral-hover",
};

/** Figma Icon Button */
export function IconButton({ label, icon, variant = "tertiary", size = "medium", type = "button", disabled, ...rest }: IconButtonProps) {
  return (
    <button
      {...rest}
      type={type}
      disabled={disabled}
      aria-label={label}
      title={label}
      className={classNames(
        "inline-flex shrink-0 items-center justify-center rounded-md transition-colors",
        size === "medium" ? "size-control-md" : "size-control-sm",
        disabled ? classNames("cursor-not-allowed text-icon-disabled", variant !== "tertiary" && "bg-bg-disabled") : VARIANTS[variant],
      )}
    >
      {icon}
    </button>
  );
}
