"use client";

import { CircleAlert } from "lucide-react";
import { SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";

/** 관객 화면을 서버에서 그리다 실패했을 때 */
export default function AudienceError({ retry }: { error: Error; retry: () => void }) {
  return (
    <main className="flex min-h-dvh flex-col justify-center bg-bg-surface">
      <EmptyState
        icon={CircleAlert}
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
