"use client";

import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useState, type ReactNode } from "react";
import { ApiError } from "./ApiError";

const MAX_RETRIES = 2;

/** 다시 불러오는 데이터(TanStack Query)를 쓰는 화면을 감싼다. 서버가 거절한 요청은 다시 보내도 같으므로 되풀이하지 않는다 */
export function QueryProvider({ children }: { children: ReactNode }) {
  const [client] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: {
            retry: (failureCount, error) => failureCount < MAX_RETRIES && !(error instanceof ApiError && isRejected(error)),
          },
        },
      }),
  );
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>;
}

function isRejected({ status }: ApiError): boolean {
  return status >= 400 && status < 500;
}
