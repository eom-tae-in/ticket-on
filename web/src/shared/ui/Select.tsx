import { ChevronDown } from "lucide-react";
import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";
import { CONTROL_SIZES, controlClassName, FieldFrame, type FieldText } from "./FieldFrame";

type SelectProps = FieldText &
  Omit<ComponentProps<"select">, "className" | "size" | "id" | "children" | "multiple"> & {
    options: readonly { value: string; label: string }[];
    /** 아직 고르지 않았을 때 보이는 글. 값은 빈 글자다 */
    placeholder?: string;
    size?: "large" | "medium";
  };

/**
 * Figma Select. 브라우저의 고르기 칸을 그대로 써서 모바일에서는 휴대폰의 고르기 창이, 데스크톱에서는 드롭다운이 열린다.
 */
export function Select({ label, labelHidden, helper, error, options, placeholder, size = "large", disabled, ...rest }: SelectProps) {
  return (
    <FieldFrame label={label} labelHidden={labelHidden} helper={helper} error={error} disabled={disabled}>
      {(control) => (
        <span className="relative">
          <select
            {...rest}
            {...control}
            disabled={disabled}
            className={classNames(
              controlClassName(!!error),
              CONTROL_SIZES[size],
              "appearance-none pe-4xl has-[option[value='']:checked]:text-text-tertiary",
            )}
          >
            {placeholder !== undefined && <option value="">{placeholder}</option>}
            {options.map(({ value, label: optionLabel }) => (
              <option key={value} value={value} className="text-text-primary">
                {optionLabel}
              </option>
            ))}
          </select>
          <ChevronDown
            aria-hidden
            className={classNames(
              "pointer-events-none absolute end-md top-1/2 size-icon-md -translate-y-1/2",
              disabled ? "text-icon-disabled" : "text-icon-primary",
            )}
          />
        </span>
      )}
    </FieldFrame>
  );
}
