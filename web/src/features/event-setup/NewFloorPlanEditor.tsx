"use client";

import { useQuery } from "@tanstack/react-query";
import { QueryView } from "@/shared/layout/QueryView";
import { venueChangePage } from "@/shared/navigation/organizerPages";
import { eventPartKey, getEventWizard, type EventPath } from "./eventSetupApi";
import { SeatMapStep } from "./SeatMapStep";

/** 옮겨 갈 장소의 새 배치도 — 초안 행사의 배치도를 행사 만들기와 같은 에디터로 그리고 장소 변경 신청으로 돌아간다 */
export function NewFloorPlanEditor({ path, draftEventId }: { path: EventPath; draftEventId: number }) {
  const draft = { ...path, eventId: draftEventId };
  const wizard = useQuery({ queryKey: eventPartKey(draft, "wizard"), queryFn: () => getEventWizard(draft) });
  return (
    <QueryView query={wizard}>
      {(data) => (
        <SeatMapStep path={draft} wizard={data} detour={{ caption: "장소 변경 · 새 배치도", backLabel: "장소 변경으로 돌아가기", page: venueChangePage(path) }} />
      )}
    </QueryView>
  );
}
