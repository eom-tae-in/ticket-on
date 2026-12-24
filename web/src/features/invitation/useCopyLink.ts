"use client";

import { useToast } from "@/shared/ui/Toast";

/** 초대권 링크를 클립보드에 복사하고 결과를 알린다 */
export function useCopyLink() {
  const showToast = useToast();
  return async (link: string) => {
    try {
      await navigator.clipboard.writeText(link);
      showToast("초대권 링크를 복사했습니다", "success");
    } catch {
      showToast("링크를 복사하지 못했습니다. 다시 시도해 주세요.", "error");
    }
  };
}
