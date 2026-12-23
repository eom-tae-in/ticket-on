"use client";

import { useRef, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { useToast } from "@/shared/ui/Toast";

/**
 * 입력 칸이 없는 행동 — 버튼 하나로 바로 하는 일. 실패하면 서버 문구를 Toast로 보인다.
 * 칸이 있는 화면은 오류를 칸 아래에 보여야 하므로 useSubmit을 쓴다. 처리 중에 또 누른 것은 무시한다.
 */
export function useAction<Args extends unknown[]>(action: (...args: Args) => Promise<void>) {
  const showToast = useToast();
  const [pending, setPending] = useState(false);
  const running = useRef(false);

  async function run(...args: Args): Promise<void> {
    if (running.current) {
      return;
    }
    running.current = true;
    setPending(true);
    try {
      await action(...args);
    } catch (caught) {
      showToast(caught instanceof ApiError ? caught.message : SERVER_FAILED_MESSAGE, "error");
    } finally {
      running.current = false;
      setPending(false);
    }
  }

  return { run, pending };
}
