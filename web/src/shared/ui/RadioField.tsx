import type { ComponentProps } from "react";
import { ChoiceFrame, type ChoiceText } from "./ChoiceFrame";

type RadioFieldProps = ChoiceText & Omit<ComponentProps<"input">, "className" | "type" | "id">;

/** Figma Radio Field — 같은 name끼리 하나만 골라진다. 묶음은 fieldset과 legend로 감싼다 */
export function RadioField({ label, description, emphasized, disabled, ...rest }: RadioFieldProps) {
  return (
    <ChoiceFrame label={label} description={description} emphasized={emphasized} disabled={disabled}>
      {(control) => (
        <span className="relative size-icon-md shrink-0">
          <input
            {...rest}
            {...control}
            type="radio"
            disabled={disabled}
            className={[
              "peer absolute inset-0 cursor-pointer appearance-none rounded-full border-2 border-border-strong bg-bg-surface hover:bg-bg-subtle",
              "checked:border-border-brand disabled:cursor-not-allowed disabled:border-border-default disabled:bg-bg-disabled",
            ].join(" ")}
          />
          <svg
            aria-hidden
            viewBox="0 0 20 20"
            className="pointer-events-none absolute inset-0 hidden fill-bg-brand peer-checked:block peer-disabled:fill-icon-disabled"
          >
            <circle cx="10" cy="10" r="5" />
          </svg>
        </span>
      )}
    </ChoiceFrame>
  );
}
