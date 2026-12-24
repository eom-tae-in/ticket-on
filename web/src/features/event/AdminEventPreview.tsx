"use client";

import { useQuery } from "@tanstack/react-query";
import { api, call } from "@/shared/api/client";
import { QueryView } from "@/shared/layout/QueryView";
import { EventDetail } from "./EventDetail";

/** 관리자가 보는 행사 상세 — 비공개 행사와 내린 페이지까지 관객이 보는 모습 그대로 연다 */
export function AdminEventPreview({ publicAddress }: { publicAddress: string }) {
  const event = useQuery({
    queryKey: ["admin", "event-page", publicAddress],
    queryFn: () => call(api.GET("/api/admin/event-pages/{publicAddress}", { params: { path: { publicAddress } } })),
  });
  return <QueryView query={event}>{(data) => <EventDetail event={data} />}</QueryView>;
}
