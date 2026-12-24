import { CircleAlert } from "lucide-react";
import { useId, type ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

export type FieldText = {
  label: string;
  /** 바로 위 제목이 이름을 대신할 때. 이름표를 그리지 않고 읽어 주는 도구에만 알린다 */
  labelHidden?: boolean;
  /** 칸 아래 도움말. 오류가 있으면 오류 문구가 대신한다 */
  helper?: string;
  /** 이 칸의 오류 문구. 있으면 칸이 오류 모양이 된다 */
  error?: string;
};

type FieldFrameProps = FieldText & {
  disabled?: boolean;
  children: (control: { id: string; "aria-invalid"?: true; "aria-describedby"?: string }) => ReactNode;
};

/** Text Field · Select · Text Area가 함께 쓰는 이름표, 도움말, 오류 문구 */
export function FieldFrame({ label, labelHidden = false, helper, error, disabled = false, children }: FieldFrameProps) {
  const id = useId();
  const messageId = `${id}-message`;
  const message = error ?? helper;

  return (
    <div className="flex w-full flex-col gap-2xs">
      <label htmlFor={id} className={labelHidden ? "sr-only" : classNames("self-start text-label-medium", disabled ? "text-text-disabled" : "text-text-primary")}>
        {label}
      </label>
      {children({ id, "aria-invalid": error ? true : undefined, "aria-describedby": message ? messageId : undefined })}
      {message && (
        <p
          id={messageId}
          className={classNames(
            "flex items-start gap-2xs text-caption",
            error ? "text-text-danger" : disabled ? "text-text-disabled" : "text-text-secondary",
          )}
        >
          {error && <CircleAlert aria-hidden className="size-icon-sm shrink-0 text-icon-danger" />}
          {message}
        </p>
      )}
    </div>
  );
}

/** 입력 칸 모양. 초점과 오류의 굵은 테두리는 안쪽으로 그려 글자가 밀리지 않는다 */
export function controlClassName(hasError: boolean): string {
  return classNames(
    "w-full rounded-md border bg-bg-surface text-text-primary placeholder:text-text-tertiary",
    "disabled:cursor-not-allowed disabled:border-border-default disabled:bg-bg-disabled disabled:text-text-disabled disabled:placeholder:text-text-disabled",
    "focus:outline-2 focus:-outline-offset-2",
    hasError
      ? "border-border-danger outline-2 -outline-offset-2 outline-border-danger"
      : "border-border-strong focus:outline-border-focus",
  );
}

export const CONTROL_SIZES = {
  large: "h-control-lg px-md text-body-large",
  medium: "h-control-md px-md text-body-medium",
};
