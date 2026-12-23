"use client";

import { Check, Minus } from "lucide-react";
import type { ComponentProps, ReactNode } from "react";
import { ChoiceFrame, type ChoiceText } from "./ChoiceFrame";

type CheckboxFieldProps = ChoiceText &
  Omit<ComponentProps<"input">, "className" | "type" | "id"> & {
    /** 묶인 항목 가운데 일부만 골랐다 */
    indeterminate?: boolean;
    trailing?: ReactNode;
  };

/** Figma Checkbox Field */
export function CheckboxField({ label, description, emphasized, indeterminate = false, trailing, disabled, ...rest }: CheckboxFieldProps) {
  return (
    <ChoiceFrame label={label} description={description} emphasized={emphasized} disabled={disabled} trailing={trailing}>
      {(control) => (
        <span className="relative flex size-icon-md shrink-0 items-center justify-center">
          <input
            {...rest}
            {...control}
            type="checkbox"
            disabled={disabled}
            ref={(input) => {
              if (input) {
                input.indeterminate = indeterminate;
              }
            }}
            className={[
              "peer absolute inset-0 cursor-pointer appearance-none rounded-xs border-2 border-border-strong bg-bg-surface hover:bg-bg-subtle",
              "checked:border-transparent checked:bg-bg-brand checked:hover:bg-bg-brand-hover",
              "indeterminate:border-transparent indeterminate:bg-bg-brand indeterminate:hover:bg-bg-brand-hover",
              "disabled:cursor-not-allowed disabled:border-border-default disabled:bg-bg-disabled disabled:hover:bg-bg-disabled",
            ].join(" ")}
          />
          <Check
            aria-hidden
            className="pointer-events-none relative hidden size-icon-sm text-icon-on-brand peer-checked:block peer-indeterminate:hidden peer-disabled:text-icon-disabled"
          />
          <Minus
            aria-hidden
            className="pointer-events-none relative hidden size-icon-sm text-icon-on-brand peer-indeterminate:block peer-disabled:text-icon-disabled"
          />
        </span>
      )}
    </ChoiceFrame>
  );
}
