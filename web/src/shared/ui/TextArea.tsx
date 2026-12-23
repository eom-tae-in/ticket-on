import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";
import { controlClassName, FieldFrame, type FieldText } from "./FieldFrame";

type TextAreaProps = FieldText & Omit<ComponentProps<"textarea">, "className" | "id">;

/** Figma Text Area — 높이는 고정이고 넘치면 안에서 스크롤한다 */
export function TextArea({ label, helper, error, disabled, ...rest }: TextAreaProps) {
  return (
    <FieldFrame label={label} helper={helper} error={error} disabled={disabled}>
      {(control) => (
        <textarea
          {...rest}
          {...control}
          disabled={disabled}
          className={classNames(controlClassName(!!error), "h-[120px] resize-none px-md py-sm text-body-medium")}
        />
      )}
    </FieldFrame>
  );
}
