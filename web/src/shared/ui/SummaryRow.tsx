import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

type SummaryRowProps = {
  label: string;
  /** 값이 길어 여러 줄이 될 수 있으면 이름 대신 값이 줄어든다 */
  wrap?: boolean;
  children: ReactNode;
};

/** 이름과 값 한 줄. `dl` 안에서 쓴다 */
export function SummaryRow({ label, wrap = false, children }: SummaryRowProps) {
  return (
    <div className="flex items-start justify-between gap-md py-2xs text-body-medium">
      <dt className={classNames("text-text-secondary", wrap && "shrink-0")}>{label}</dt>
      <dd className={wrap ? "min-w-0 text-end" : "shrink-0"}>{children}</dd>
    </div>
  );
}
