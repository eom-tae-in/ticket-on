"use client";

import { useEffect, useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { Banner } from "@/shared/ui/Banner";
import { getOAuthResult } from "./accountApi";

/** 카카오·구글 로그인이 실패해 돌아왔을 때 까닭을 보인다. 까닭은 서버가 세션에 들고 있다 */
export function OAuthFailure() {
  const [message, setMessage] = useState<string>();

  useEffect(() => {
    getOAuthResult().then(
      (result) => setMessage(result.error?.message),
      (error: unknown) => setMessage(error instanceof ApiError ? error.message : undefined),
    );
  }, []);

  return message ? <Banner tone="danger" title={message} /> : null;
}
