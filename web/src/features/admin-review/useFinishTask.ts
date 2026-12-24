"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useToast } from "@/shared/ui/Toast";
import { WORK_QUEUE_KEY } from "./adminReviewApi";
import { WORK_QUEUE_PAGE } from "./workKinds";

/** 처리를 마친 뒤 — 그 건을 다시 읽게 하고 처리 목록으로 돌아간다 */
export function useFinishTask(taskKey: readonly unknown[]) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();

  return async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY });
    queryClient.removeQueries({ queryKey: taskKey });
    showToast(message, "success");
    router.push(WORK_QUEUE_PAGE);
  };
}
