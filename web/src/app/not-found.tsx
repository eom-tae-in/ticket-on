import type { Metadata } from "next";
import { SearchX } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";

export const metadata: Metadata = { title: "페이지를 찾을 수 없습니다" };

/** 없는 주소를 열었을 때 */
export default function NotFound() {
  return (
    <main className="flex min-h-dvh flex-col justify-center bg-bg-surface">
      <EmptyState
        icon={SearchX}
        headingLevel={1}
        title="페이지를 찾을 수 없습니다"
        description="주소가 바뀌었거나 없는 페이지입니다. 주소를 다시 확인해 주세요."
        action={
          <ButtonLink variant="secondary" size="medium" href="/">
            처음 화면으로
          </ButtonLink>
        }
      />
    </main>
  );
}
