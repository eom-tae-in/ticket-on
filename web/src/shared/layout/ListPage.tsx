import type { ReactNode } from "react";
import { TopAppBar } from "@/shared/ui/TopAppBar";

/** 마이에서 들어가는 화면 — 휴대폰 너비에 줄 목록을 담는다 */
export function ListPage({ title, backHref, children }: { title: string; backHref: string; children: ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <TopAppBar title={title} backHref={backHref} />
      {children}
    </main>
  );
}

type ListSectionProps = {
  title?: string;
  /** 목록 아래 작은 글 */
  note?: ReactNode;
  /** {@link ListRow}, LinkRow */
  children: ReactNode;
};

/** 줄 목록 한 묶음 */
export function ListSection({ title, note, children }: ListSectionProps) {
  return (
    <section>
      {title ? <h2 className="px-lg pt-md pb-xs text-label-medium text-text-secondary">{title}</h2> : <div className="h-md" />}
      <div className="bg-bg-surface px-md">{children}</div>
      {note && <p className="px-lg pt-xs text-body-small text-text-secondary">{note}</p>}
    </section>
  );
}
