import { classNames } from "@/shared/lib/classNames";

export type ButtonVariant = "primary" | "secondary" | "tertiary" | "danger";
export type ButtonSize = "large" | "medium";

const BASE = "inline-flex items-center justify-center rounded-md text-center transition-colors";

const SIZES: Record<ButtonSize, string> = {
  large: "min-h-control-lg gap-xs px-lg text-label-large",
  medium: "min-h-control-md gap-2xs px-md text-label-medium",
};

const VARIANTS: Record<ButtonVariant, string> = {
  primary: "bg-bg-brand text-text-on-brand hover:bg-bg-brand-hover active:bg-bg-brand-pressed",
  secondary: "bg-bg-neutral text-text-primary hover:bg-bg-neutral-hover active:bg-bg-neutral-pressed",
  tertiary: "text-text-brand hover:bg-bg-neutral active:bg-bg-neutral-hover",
  danger: "bg-bg-danger text-text-on-danger hover:bg-bg-danger-hover active:bg-bg-danger-pressed",
};

export type ButtonStyle = {
  /** 한 화면에 primary는 하나. danger는 되돌릴 수 없는 행동에만 쓰고 확인 Dialog와 함께 둔다 */
  variant?: ButtonVariant;
  /** large는 모바일 하단의 주요 행동, medium은 그 밖 */
  size?: ButtonSize;
  /** 가로를 꽉 채운다 */
  fullWidth?: boolean;
};

export function buttonClassName({ variant = "primary", size = "large", fullWidth = false }: ButtonStyle, disabled = false): string {
  return classNames(
    BASE,
    SIZES[size],
    fullWidth && "w-full",
    disabled ? classNames("cursor-not-allowed text-text-disabled", variant !== "tertiary" && "bg-bg-disabled") : VARIANTS[variant],
  );
}
