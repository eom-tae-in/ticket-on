"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { eventKey, type EventPath } from "@/shared/event/organizerEventApi";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { useToast } from "@/shared/ui/Toast";

/** 마친 뒤 — 행사를 모두 새로 불러오고 예매 현황으로 돌아간다 */
export function useFinishChange(path: EventPath): (message: string) => void {
  const queryClient = useQueryClient();
  const router = useRouter();
  const showToast = useToast();

  return (message) => {
    void queryClient.invalidateQueries({ queryKey: eventKey(path) });
    showToast(message, "success");
    router.push(bookingStatusPage(path.organizerId, path.eventId));
  };
}
