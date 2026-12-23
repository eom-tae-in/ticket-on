import { EyeOff } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { TopAppBar } from "@/shared/ui/TopAppBar";

/** 없거나 지운 행사 — 까닭은 서버가 준 문구 그대로 보인다 */
export function EventUnavailable({ message }: { message: string }) {
  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="행사 상세" backHref="/" />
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
