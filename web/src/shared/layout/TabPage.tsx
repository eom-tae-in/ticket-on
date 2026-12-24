import type { ReactNode } from "react";
import { BottomTabs } from "./BottomTabs";

type TabPageProps = {
  title: string;
  description?: string;
  children: ReactNode;
};

/** 아래 탭으로 여는 화면 — 큰 제목과 탭. 뒤로 가기는 두지 않는다 */
export function TabPage({ title, description, children }: TabPageProps) {
  return (
    <div className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas">
      <main className="flex flex-1 flex-col">
        <header className="bg-bg-surface px-lg py-sm">
          <h1 className="text-heading-large text-text-primary">{title}</h1>
          {description && <p className="mt-2xs text-body-small text-text-secondary">{description}</p>}
        </header>
        {children}
      </main>
      <BottomTabs />
    </div>
  );
}
