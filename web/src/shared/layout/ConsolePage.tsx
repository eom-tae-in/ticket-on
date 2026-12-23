import type { ReactNode } from "react";

/** 주최·관리자 화면의 틀 — 왼쪽 메뉴와 오른쪽 내용 */
export function ConsolePage({ sidebar, children }: { sidebar: ReactNode; children: ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col bg-bg-canvas lg:flex-row">
      {sidebar}
      <main className="flex min-w-0 flex-1 flex-col px-md pt-2xl pb-4xl md:px-2xl">{children}</main>
    </div>
  );
}
