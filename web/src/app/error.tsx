"use client";

import { CircleAlert } from "lucide-react";
import { SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";

/** 화면을 그리다 실패했을 때. 관객 · 주최자 · 관리자 · 검표가 함께 쓴다 */
export default function PageError({ retry }: { error: Error; retry: () => void }) {
  return (
    <main className="flex min-h-dvh flex-col justify-center bg-bg-surface">
      <EmptyState
        icon={CircleAlert}
        headingLevel={1}
        title={SERVER_FAILED_MESSAGE}
        action={
          <Button variant="secondary" size="medium" onClick={retry}>
            다시 불러오기
          </Button>
        }
      />
    </main>
  );
}
