import type { ReactNode } from "react";

type CardProps = {
  title?: string;
  /** 제목 오른쪽에 두는 버튼이나 스위치 */
  action?: ReactNode;
  children: ReactNode;
};

/** 흰 바탕에 테두리가 있는 묶음 — 주최·관리자 화면에서 내용을 나눈다 */
export function Card({ title, action, children }: CardProps) {
  return (
    <section className="flex min-w-0 flex-col gap-md rounded-lg border border-border-default bg-bg-surface p-xl">
      {title && (
        <div className="flex items-center justify-between gap-md">
          <h2 className="text-heading-small text-text-primary">{title}</h2>
          {action}
        </div>
      )}
      {children}
    </section>
  );
}
