"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { eventKey, eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { formatSession } from "@/shared/lib/sessionTime";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { useToast } from "@/shared/ui/Toast";
import { getPendingChanges, withdrawChange, type PendingChange } from "./eventConsoleApi";

/** 승인을 기다리는 연기 · 장소 변경 — 무엇이 바뀌는지 보이고 거둘 수 있다 */
export function PendingChangeBanners({ event }: { event: EventPath }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const pending = useQuery({ queryKey: [...eventPartKey(event, "changes"), "pending"], queryFn: () => getPendingChanges(event) });
  const [withdrawing, setWithdrawing] = useState<number>();
  const withdraw = useAction(async (requestId: number) => {
    setWithdrawing(undefined);
    await withdrawChange(event, requestId);
    await queryClient.invalidateQueries({ queryKey: eventKey(event) });
    showToast("신청을 거뒀습니다", "success");
  });

  return (
    <>
      {pending.data?.map((change) => (
        <Banner
          key={change.requestId}
          title={change.kind === "POSTPONEMENT" ? "연기 승인을 기다리고 있습니다" : "장소 변경 승인을 기다리고 있습니다"}
          action={
            <Button variant="tertiary" size="medium" pending={withdraw.pending} onClick={() => setWithdrawing(change.requestId)}>
              신청 취소
            </Button>
          }
        >
          {describe(change)}. 승인되면 예매자 전원에게 문자와 이메일이 갑니다.
        </Banner>
      ))}
      <Dialog
        open={withdrawing !== undefined}
        title="신청을 거둘까요?"
        onClose={() => setWithdrawing(undefined)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setWithdrawing(undefined)}>
              닫기
            </Button>
            <Button size="medium" onClick={() => withdrawing !== undefined && withdraw.run(withdrawing)}>
              신청 취소
            </Button>
          </>
        }
      >
        일정과 장소는 지금 그대로입니다. 다시 신청할 수 있습니다.
      </Dialog>
    </>
  );
}

/** 새벽 소극장 → 소극장 물결 · 3/21 (토) 14:00 → 3/28 (토) 14:00 */
function describe({ venue, sessions, newFloorPlan }: PendingChange): string {
  return [
    venue && `${venue.before.name} → ${venue.after.name}`,
    newFloorPlan && "새 배치도로 좌석 재배정",
    ...sessions.map(({ before, after }) => `${formatSession(before)} → ${formatSession(after)}`),
  ]
    .filter(Boolean)
    .join(" · ");
}
