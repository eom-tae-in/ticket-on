import { useId, type ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

export type ChoiceText = {
  label: string;
  description?: string;
  /** 다른 것을 묶는 큰 항목 — 글자를 굵게 */
  emphasized?: boolean;
};

type ChoiceFrameProps = ChoiceText & {
  disabled?: boolean;
  /** 줄 오른쪽 끝에 두는 것(약관 보기 링크 등). 눌러도 골라지지 않는다 */
  trailing?: ReactNode;
  children: (control: { id: string; "aria-describedby"?: string }) => ReactNode;
};

/** Checkbox Field · Radio Field가 함께 쓰는 줄. 글자까지 줄 전체가 누르는 영역이다 */
export function ChoiceFrame({ label, description, emphasized = false, disabled = false, trailing, children }: ChoiceFrameProps) {
  const id = useId();
  const descriptionId = `${id}-description`;

  return (
    <div className="flex w-full items-start gap-xs">
      <label
        htmlFor={id}
        className={classNames("flex min-w-0 flex-1 items-start gap-sm py-sm", disabled ? "cursor-not-allowed" : "cursor-pointer")}
      >
        {children({ id, "aria-describedby": description ? descriptionId : undefined })}
        <span className="flex min-w-0 flex-1 flex-col gap-3xs">
          <span
            className={classNames(
              emphasized ? "text-heading-small" : "text-body-medium",
              disabled ? "text-text-disabled" : "text-text-primary",
            )}
          >
            {label}
          </span>
          {description && (
            <span id={descriptionId} className={classNames("text-caption", disabled ? "text-text-disabled" : "text-text-secondary")}>
              {description}
            </span>
          )}
        </span>
      </label>
      {trailing}
    </div>
  );
}
