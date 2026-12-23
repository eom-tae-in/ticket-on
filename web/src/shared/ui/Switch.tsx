import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";

type SwitchProps = Omit<ComponentProps<"button">, "className" | "children" | "role" | "aria-checked" | "aria-label" | "onClick"> & {
  /** 무엇을 켜고 끄는지 */
  label: string;
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
};

/** Figma Switch — 누르면 바로 반영되는 설정에만. 저장 버튼이 있는 화면에는 Checkbox Field를 쓴다 */
export function Switch({ label, checked, onCheckedChange, disabled, ...rest }: SwitchProps) {
  return (
    <button
      {...rest}
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      disabled={disabled}
      onClick={() => onCheckedChange(!checked)}
      // 그림은 24px이지만 누르는 높이는 44px
      className="inline-flex h-control-md w-control-md shrink-0 items-center rounded-full disabled:cursor-not-allowed"
    >
      <span
        aria-hidden
        className={classNames(
          "flex h-icon-lg w-full items-center rounded-full p-3xs transition-colors",
          checked ? "justify-end" : "justify-start",
          disabled ? "bg-bg-disabled" : checked ? "bg-bg-brand" : "bg-bg-control-off",
        )}
      >
        <span className="size-icon-md rounded-full bg-bg-control-thumb" />
      </span>
    </button>
  );
}
