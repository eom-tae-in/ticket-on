import type { ComponentProps, ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";
import { CONTROL_SIZES, controlClassName, FieldFrame, type FieldText } from "./FieldFrame";

type TextFieldProps = FieldText &
  Omit<ComponentProps<"input">, "className" | "size" | "id"> & {
    /** large는 관객 모바일, medium은 주최·관리자 데스크톱 */
    size?: "large" | "medium";
    /** 칸 오른쪽에 붙는 버튼([랜덤 생성] 등) */
    beside?: ReactNode;
  };

/** Figma Text Field */
export function TextField({ label, labelHidden, helper, error, size = "large", beside, disabled, ...rest }: TextFieldProps) {
  return (
    <FieldFrame label={label} labelHidden={labelHidden} helper={helper} error={error} disabled={disabled}>
      {(control) => (
        <div className="flex items-center gap-sm">
          <input
            {...rest}
            {...control}
            disabled={disabled}
            className={classNames(controlClassName(!!error), CONTROL_SIZES[size], "min-w-0 flex-1")}
          />
          {beside}
        </div>
      )}
    </FieldFrame>
  );
}
