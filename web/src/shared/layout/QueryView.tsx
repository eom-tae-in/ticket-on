"use client";

import type { UseQueryResult } from "@tanstack/react-query";
import { CircleAlert, LoaderCircle } from "lucide-react";
import type { ReactNode } from "react";
import { SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";

type QueryViewProps<Data> = {
  query: UseQueryResult<Data>;
  children: (data: Data) => ReactNode;
};

/** 불러온 값을 그린다. 불러오는 동안과 실패했을 때의 모습을 함께 다룬다. 한 번 불러온 뒤에는 새로 고치지 못해도 보던 값을 둔다 */
export function QueryView<Data>({ query, children }: QueryViewProps<Data>) {
  if (query.data !== undefined) {
    return children(query.data);
  }
  if (query.isError) {
    return (
      <EmptyState
        icon={CircleAlert}
        title={query.error.message || SERVER_FAILED_MESSAGE}
        action={
          <Button variant="secondary" size="medium" pending={query.isFetching} onClick={() => query.refetch()}>
            다시 불러오기
          </Button>
        }
      />
    );
  }
  return <Loading />;
}

export function Loading() {
  return (
    <div role="status" aria-label="불러오는 중" className="flex justify-center p-3xl">
      <LoaderCircle aria-hidden className="size-icon-xl animate-spin text-icon-disabled motion-reduce:animate-none" />
    </div>
  );
}
