"use client";

import { Share2 } from "lucide-react";
import { IconButton } from "@/shared/ui/IconButton";
import { useToast } from "@/shared/ui/Toast";

/** 행사 링크 나누기. 휴대폰에서는 공유 창을 열고, 공유 창이 없으면 주소를 복사한다 */
export function ShareButton({ title, variant }: { title: string; variant?: "secondary" | "tertiary" }) {
  const showToast = useToast();

  async function share() {
    // 미리보기 열쇠 같은 뒤의 값은 빼고 행사 주소만 나눈다
    const url = window.location.origin + window.location.pathname;
    try {
      if (navigator.share) {
        await navigator.share({ title, url });
      } else {
        await navigator.clipboard.writeText(url);
        showToast("행사 링크를 복사했습니다", "success");
      }
    } catch (error) {
      if (!(error instanceof DOMException && error.name === "AbortError")) {
        showToast("링크를 나누지 못했습니다. 주소창의 주소를 복사해 주세요.", "error");
      }
    }
  }

  return <IconButton label="공유하기" variant={variant} icon={<Share2 aria-hidden className="size-icon-lg" />} onClick={share} />;
}
