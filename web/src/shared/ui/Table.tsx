import type { ReactNode } from "react";
import { classNames } from "@/shared/lib/classNames";

export type Column = {
  label: string;
  /** 머리글을 화면에는 보이지 않고 읽어 주기만 한다 — 줄 메뉴 칸 */
  hidden?: boolean;
  align?: "start" | "end";
  /** 너비 클래스(w-[140px]). 없으면 남는 너비를 나눠 가진다 */
  width?: string;
};

/** Figma Table Header Cell — 주최·관리자 화면의 표. 좁은 화면에서는 표만 가로로 스크롤한다 */
export function Table({ label, columns, children }: { label: string; columns: readonly Column[]; children: ReactNode }) {
  return (
    // 키보드로도 가로로 넘길 수 있게 초점을 받는다. relative — 읽어 주기만 하는 머리글이 스크롤 상자 밖으로 나가 화면 너비를 늘리지 않게 한다
    <div role="group" aria-label={label} tabIndex={0} className="relative overflow-x-auto rounded-lg border border-border-default bg-bg-surface">
      <table aria-label={label} className="w-full border-collapse">
        <thead className="bg-bg-subtle">
          <tr>
            {columns.map(({ label: columnLabel, hidden, align, width }) => (
              <th
                key={columnLabel}
                scope="col"
                className={classNames(
                  "h-[40px] px-md text-label-small whitespace-nowrap text-text-secondary",
                  align === "end" ? "text-end" : "text-start",
                  width,
                )}
              >
                {hidden ? <span className="sr-only">{columnLabel}</span> : columnLabel}
              </th>
            ))}
          </tr>
        </thead>
        <tbody>{children}</tbody>
      </table>
    </div>
  );
}

/** 표의 한 줄 */
export function TableRow({ children }: { children: ReactNode }) {
  return <tr className="border-t border-border-subtle">{children}</tr>;
}

type TableCellProps = { align?: "start" | "end"; /** 아래 작은 글 */ caption?: ReactNode; primary?: boolean; children?: ReactNode };

/** Figma Table Cell — primary는 줄을 대표하는 칸 */
export function TableCell({ align = "start", caption, primary = false, children }: TableCellProps) {
  return (
    <td
      className={classNames(
        "h-[52px] px-md py-xs",
        align === "end" ? "text-end tabular-nums" : "text-start",
        primary ? "text-label-medium text-text-primary" : "text-body-medium whitespace-nowrap text-text-secondary",
      )}
    >
      {children}
      {caption && <div className="text-caption text-text-secondary">{caption}</div>}
    </td>
  );
}
