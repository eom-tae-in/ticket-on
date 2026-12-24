import type { ReactNode } from "react";
import { Badge } from "@/shared/ui/Badge";

/** 받은 링크로 여는 화면의 틀 — 공유받은 티켓, 초대권. 가입하지 않은 사람이 보므로 메뉴가 없다 */
export function LinkPage({ badge, children }: { badge: string; children: ReactNode }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-canvas px-xl pb-xl">
      <header className="-mx-2xs flex min-h-[56px] items-center justify-between gap-sm">
        <p className="text-heading-small text-text-primary">
          ticket-<span className="text-text-brand">on</span>
        </p>
        <Badge>{badge}</Badge>
      </header>
      {children}
    </main>
  );
}
