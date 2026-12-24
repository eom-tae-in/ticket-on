import type { ReactNode } from "react";

type SelectionBarProps = {
  /** 선택한 좌석 2석. 고르기 전에는 무엇을 하라는지 */
  title: string;
  /** 고른 것의 목록이나 도움말 */
  children?: ReactNode;
  /** 합계. 고르기 전에는 없다 */
  total?: string;
  /** Button(large, fullWidth) */
  action: ReactNode;
};

/** Figma Selection Bar — 화면 아래에 붙는 고른 것과 합계, 다음 버튼 */
export function SelectionBar({ title, children, total, action }: SelectionBarProps) {
  return (
    <section aria-label="선택한 것" className="flex flex-col gap-sm bg-bg-surface-raised px-md pt-md pb-xl shadow-sheet">
      <div aria-live="polite" className="flex flex-col gap-xs">
        <h2 className="text-label-medium text-text-primary">{title}</h2>
        <div className="flex items-end justify-between gap-md">
          <div className="min-w-0 text-body-medium text-text-secondary">{children}</div>
          {total && (
            <p className="shrink-0 text-heading-medium text-text-primary">
              <span className="sr-only">합계 </span>
              {total}
            </p>
          )}
        </div>
      </div>
      {action}
    </section>
  );
}
