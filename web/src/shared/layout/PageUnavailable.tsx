import { EyeOff } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { TopAppBar } from "@/shared/ui/TopAppBar";

/** 링크로 들어왔지만 볼 수 없는 관객 화면 — 까닭과 행사 목록으로 가는 길 */
export function PageUnavailable({ title, message }: { title: string; message: string }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title={title} backHref="/" />
      <div className="my-auto">
        <EmptyState
          icon={EyeOff}
          title={message}
          action={
            <ButtonLink href="/" variant="secondary" size="medium">
              다른 행사 보기
            </ButtonLink>
          }
        />
      </div>
    </main>
  );
}
