"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { useToast } from "@/shared/ui/Toast";
import { eventKey, eventPartKey, type EventPath, type FloorPlan } from "./eventSetupApi";

export type EditFloorPlan = (send: () => Promise<unknown>, preview?: (plan: FloorPlan) => FloorPlan) => Promise<boolean>;

type FloorPlanEdit = {
  edit: EditFloorPlan;
  /** 입력 칸이 있는 창에서 쓴다. 실패하면 그 오류를 던져 칸 아래에 보이게 한다 */
  save: (send: () => Promise<unknown>) => Promise<void>;
  /** 아직 서버로 보내지 못한 것이 있다 */
  pending: boolean;
};

/**
 * 배치도 고치기 — 화면에 먼저 반영하고 서버에는 차례로 보낸다. 좌석을 칠할 때마다 기다리지 않아도 된다.
 * 실패하면 알리고, 다 보낸 뒤 서버의 배치도를 다시 불러와 맞춘다.
 */
export function useFloorPlanEdit(path: EventPath): FloorPlanEdit {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const queue = useRef<Promise<unknown>>(Promise.resolve());
  const [waiting, setWaiting] = useState(0);
  const waitingCount = useRef(0);
  const floorPlanKey = eventPartKey(path, "floor-plan");

  function changeWaiting(change: 1 | -1) {
    waitingCount.current += change;
    setWaiting(waitingCount.current);
  }

  function save(send: () => Promise<unknown>): Promise<void> {
    changeWaiting(1);
    // 먼저 보낸 조회가 늦게 와서 방금 그린 것을 덮지 않게 한다
    void queryClient.cancelQueries({ queryKey: floorPlanKey });
    const sent = queue.current.then(async () => {
      try {
        await send();
      } finally {
        if (waitingCount.current === 1) {
          await queryClient.invalidateQueries({ queryKey: eventKey(path) });
        }
        changeWaiting(-1);
      }
    });
    // 하나가 실패해도 뒤에 기다리는 것은 보낸다
    queue.current = sent.catch(() => undefined);
    return sent;
  }

  const edit: EditFloorPlan = async (send, preview) => {
    const sent = save(send);
    if (preview) {
      queryClient.setQueryData<FloorPlan>(floorPlanKey, (plan) => plan && preview(plan));
    }
    try {
      await sent;
      return true;
    } catch (caught) {
      showToast(caught instanceof ApiError ? caught.message : SERVER_FAILED_MESSAGE, "error");
      return false;
    }
  };

  return { edit, save, pending: waiting > 0 };
}
