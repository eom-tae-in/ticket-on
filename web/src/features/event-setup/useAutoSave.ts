"use client";

import { useEffect, useRef, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";

export type AutoSave<Values> = {
  /** 바뀐 것이 있으면 저장한다. 앞선 저장이 끝나기를 기다렸다가 차례로 보낸다. 저장됐으면(바뀐 것이 없어도) true */
  save: (values: Values) => Promise<boolean>;
  /** 화면을 닫으려 할 때 아직 저장하지 않은 것이 있으면 브라우저가 묻게 한다 */
  track: (values: Values) => void;
  pending: boolean;
  /** 칸 이름 → 그 칸의 오류 */
  fieldErrors: Readonly<Record<string, string>>;
  /** 칸에 붙지 않는 오류 */
  formError: ApiError | undefined;
  /** 고치기 시작한 칸의 오류를 지운다 */
  clearFieldErrors: (...names: string[]) => void;
};

type Options = {
  /** 특정 칸 때문에 난 오류를 그 칸 아래에 보인다 — 서버 오류 코드 → 칸 이름 */
  fieldOfCode?: Readonly<Record<string, string>>;
};

/** 저장 버튼이 없는 화면의 저장 — 칸을 벗어날 때와 단계를 옮길 때 부른다 */
export function useAutoSave<Values>(
  initialValues: Values,
  send: (values: Values) => Promise<void>,
  { fieldOfCode = {} }: Options = {},
): AutoSave<Values> {
  const [pending, setPending] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Readonly<Record<string, string>>>({});
  const [formError, setFormError] = useState<ApiError>();
  const [initialKey] = useState(() => JSON.stringify(initialValues));
  const savedKey = useRef(initialKey);
  const currentKey = useRef(initialKey);
  const queue = useRef<Promise<boolean>>(Promise.resolve(true));

  useEffect(() => {
    const askBeforeUnload = (event: BeforeUnloadEvent) => {
      if (currentKey.current !== savedKey.current) {
        event.preventDefault();
      }
    };
    window.addEventListener("beforeunload", askBeforeUnload);
    return () => window.removeEventListener("beforeunload", askBeforeUnload);
  }, []);

  function showError(error?: ApiError) {
    const fieldOfError = error && fieldOfCode[error.code];
    const errors = { ...error?.fieldErrors, ...(fieldOfError && { [fieldOfError]: error.message }) };
    setFieldErrors(errors);
    setFormError(Object.keys(errors).length === 0 ? error : undefined);
  }

  function clearFieldErrors(...names: string[]) {
    setFieldErrors((errors) => Object.fromEntries(Object.entries(errors).filter(([name]) => !names.includes(name))));
  }

  async function saveNow(values: Values): Promise<boolean> {
    const key = JSON.stringify(values);
    if (key === savedKey.current) {
      showError();
      return true;
    }
    setPending(true);
    try {
      await send(values);
      savedKey.current = key;
      showError();
      return true;
    } catch (caught) {
      showError(caught instanceof ApiError ? caught : new ApiError(SERVER_FAILED_MESSAGE, 0, "", {}));
      return false;
    } finally {
      setPending(false);
    }
  }

  function track(values: Values) {
    currentKey.current = JSON.stringify(values);
  }

  function save(values: Values): Promise<boolean> {
    track(values);
    queue.current = queue.current.then(() => saveNow(values));
    return queue.current;
  }

  return { save, track, pending, fieldErrors, formError, clearFieldErrors };
}
