import type { ReactNode } from "react";
import { TopAppBar } from "@/shared/ui/TopAppBar";

type NarrowPageProps = {
  title?: string;
  backHref: string;
  children: ReactNode;
};

/**
 * 휴대폰 너비의 한 줄 화면 — 로그인, 가입처럼 칸을 차례로 채우는 화면. 데스크톱에서는 같은 너비로 가운데에 둔다.
 *
 * 아래에 붙는 주요 버튼은 {@link BottomAction}으로 감싼다.
 */
export function NarrowPage({ title, backHref, children }: NarrowPageProps) {
  return (
    <div className="flex min-h-dvh flex-col bg-bg-surface">
      <div className="mx-auto flex w-full max-w-[480px] flex-1 flex-col">
        <TopAppBar title={title} backHref={backHref} />
        <main className="flex flex-1 flex-col px-lg pt-xs pb-xl">{children}</main>
      </div>
    </div>
  );
}

/**
 * 화면 아래에 붙는 주요 버튼. 내용이 길면 스크롤하는 동안에도 보인다. 데스크톱에서는 내용 바로 아래에 둔다.
 * 보내기에 실패한 까닭도 함께 넣는다. 그래야 누른 자리에서 바로 보인다.
 */
export function BottomAction({ children }: { children: ReactNode }) {
  return (
    <div className="sticky bottom-0 -mx-lg mt-auto -mb-xl flex flex-col gap-sm bg-bg-surface px-lg pt-sm pb-lg md:static md:mt-0">
      {children}
    </div>
  );
}
