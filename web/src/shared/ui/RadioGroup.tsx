import { CircleAlert } from "lucide-react";
import { useId, type ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

type RadioGroupProps = {
  label: string;
  /** 고르지 않았을 때의 오류 문구 */
  error?: string;
  /** Radio Field 둘 이상. 넓은 화면에서는 나란히 놓인다 */
  children: ReactNode;
  /** 설명이 긴 항목은 넓은 화면에서도 아래로 쌓는다 */
  stacked?: boolean;
};

/** Radio Field를 한 질문으로 묶는다 */
export function RadioGroup({ label, error, stacked = false, children }: RadioGroupProps) {
  const errorId = useId();

  return (
    <fieldset className="flex w-full flex-col gap-2xs" aria-describedby={error ? errorId : undefined}>
      <legend className="text-label-medium text-text-primary">{label}</legend>
      <div className={classNames("grid gap-x-xl", !stacked && "md:auto-cols-fr md:grid-flow-col")}>{children}</div>
      {error && (
        <p id={errorId} className="flex items-start gap-2xs text-caption text-text-danger">
          <CircleAlert aria-hidden className="size-icon-sm shrink-0 text-icon-danger" />
          {error}
        </p>
      )}
    </fieldset>
  );
}
