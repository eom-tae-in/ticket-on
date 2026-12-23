"use client";

import { useRef, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";

type Options = {
  /** 특정 칸 때문에 난 오류를 그 칸 아래에 보인다 — 서버 오류 코드 → 칸 이름 */
  fieldOfCode?: Readonly<Record<string, string>>;
};

/**
 * 서버로 보내기 — 처리 중인지, 실패했으면 어떤 문구를 어디에 보일지 다룬다.
 * 처리 중에 또 누른 것은 무시한다.
 */
export function useSubmit<Args extends unknown[]>(action: (...args: Args) => Promise<void>, { fieldOfCode = {} }: Options = {}) {
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<ApiError>();
  const running = useRef(false);

  async function submit(...args: Args): Promise<void> {
    if (running.current) {
      return;
    }
    running.current = true;
    setPending(true);
    setError(undefined);
    try {
      await action(...args);
    } catch (caught) {
      setError(caught instanceof ApiError ? caught : new ApiError(SERVER_FAILED_MESSAGE, 0, "", {}));
    } finally {
      running.current = false;
      setPending(false);
    }
  }

  const fieldOfError = error && fieldOfCode[error.code];
  const fieldErrors: Readonly<Record<string, string>> = error
    ? { ...error.fieldErrors, ...(fieldOfError && { [fieldOfError]: error.message }) }
    : {};
  /** 칸에 붙지 않는 오류. 칸 아래에 보인 것은 여기서 빠진다 */
  const formError = error && Object.keys(fieldErrors).length === 0 ? error : undefined;

  return { submit, pending, fieldErrors, formError };
}
