import { Check } from "lucide-react";
import type { ComponentProps } from "react";
import { classNames } from "@/shared/lib/classNames";

type SessionOptionProps = Omit<ComponentProps<"input">, "className" | "type" | "children"> & {
  /** 19:30. 종일형이면 운영 시간 */
  time: string;
  performers?: string | null;
  /** 잔여 5석, 매진, 예매 마감 */
  status: string;
  /** 얼마 남지 않아 눈에 띄게 할 때 */
  urgent?: boolean;
};

/** Figma Session Option — 같은 name끼리 하나만 골라진다. 묶음은 fieldset과 legend로 감싼다 */
export function SessionOption({ time, performers, status, urgent = false, disabled = false, ...rest }: SessionOptionProps) {
  return (
    <label
      className={classNames(
        "group relative flex min-h-[72px] items-center gap-sm rounded-md border p-md has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-border-focus",
        disabled
          ? "cursor-not-allowed border-border-default bg-bg-disabled"
          : "cursor-pointer border-border-default bg-bg-surface hover:bg-bg-subtle has-checked:border-border-brand has-checked:bg-bg-brand-subtle has-checked:ring-1 has-checked:ring-border-brand",
      )}
    >
      <input {...rest} type="radio" disabled={disabled} className="peer sr-only" />
      <span className={classNames("shrink-0 text-heading-medium", disabled ? "text-text-tertiary" : "text-text-primary")}>{time}</span>
      <span className="flex min-w-0 flex-1 flex-col">
        {performers && (
          <span className={classNames("text-label-medium", disabled ? "text-text-tertiary" : "text-text-primary")}>{performers}</span>
        )}
        <span className={classNames("text-body-small", disabled ? "text-text-danger" : urgent ? "text-text-warning" : "text-text-secondary")}>
          {status}
        </span>
      </span>
      <Check aria-hidden className="hidden size-icon-lg shrink-0 text-icon-brand group-has-checked:block" />
    </label>
  );
}
