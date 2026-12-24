"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import type { EventPath } from "@/shared/event/organizerEventApi";
import { ReassignmentTable, type ReassignedGroup } from "@/shared/event/ReassignmentTable";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useAction } from "@/shared/lib/useAction";
import { newFloorPlanPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { startNewFloorPlan, type NewFloorPlan } from "./eventChangeApi";
import { moveTo, withSeating, type Seating } from "./reassignment";
import { SeatAdjustDialog } from "./SeatAdjustDialog";

type NewFloorPlanSectionProps = {
  path: EventPath;
  floorPlan: NewFloorPlan;
  seating: Seating;
  onSeatingChange: (seating: Seating) => void;
};

/** 새 배치도를 그리고 옮겨 갈 자리를 확인한다 */
export function NewFloorPlanSection({ path, floorPlan, seating, onSeatingChange }: NewFloorPlanSectionProps) {
  const router = useRouter();
  const [adjusting, setAdjusting] = useState<number>();
  const { draftEventId, zonesMatch, reassignment, zones } = floorPlan;
  const groups = withSeating(reassignment.groups, seating, zones);
  const adjusted = groups.find(({ seats }) => seats[0].ticketId === adjusting);
  const draw = useAction(async () => {
    router.push(newFloorPlanPage(path, draftEventId ?? (await startNewFloorPlan(path))));
  });

  return (
    <section aria-label="새 배치도" className="flex flex-col gap-md">
      <Banner
        title={draftEventId == null ? "새 장소의 좌석 배치도를 그려 주세요" : "새 배치도를 그리고 있습니다"}
        action={
          <Button variant="tertiary" size="medium" pending={draw.pending} onClick={() => draw.run()}>
            {draftEventId == null ? "배치도 그리기" : "배치도 고치기"}
          </Button>
        }
      >
        지금 배치도를 복사해 고칩니다. 구역의 이름과 가격은 그대로 두세요. 승인되기 전에는 지금 배치도로 계속 팝니다.
      </Banner>
      {!zonesMatch && (
        <Banner tone="danger" title="구역이 지금과 다릅니다">
          새 배치도의 구역은 이름, 가격, 정원이 지금과 같아야 합니다. 배치도를 고쳐 주세요.
        </Banner>
      )}
      {reassignment.shortages.length > 0 && (
        <Banner tone="danger" title="새 배치도에 자리가 모자랍니다">
          <ul>
            {reassignment.shortages.map(({ sessionId, session, zoneName, tickets, seats }) => (
              <li key={`${sessionId}-${zoneName}`}>
                {formatSession(session)} {zoneName}: 티켓 {formatNumber(tickets)}장, 좌석 {formatNumber(seats)}석
              </li>
            ))}
          </ul>
          자리를 늘리거나 회차를 취소해야 신청할 수 있습니다.
        </Banner>
      )}
      {draftEventId != null && groups.length > 0 && (
        <div className="flex flex-col gap-sm">
          <div>
            <h2 className="text-label-large text-text-primary">좌석 재배정</h2>
            <p className="text-body-small text-text-secondary">일행은 붙여서, 원래 앞자리였던 분부터 앞자리에 앉혔습니다.</p>
          </div>
          <ReassignmentTable groups={groups} action={(group) => <AdjustButton group={group} onAdjust={setAdjusting} />} />
        </div>
      )}
      {adjusted && (
        <SeatAdjustDialog
          group={adjusted}
          zones={zones}
          takenSeatIds={
            new Set(groups.filter(({ sessionId }) => sessionId === adjusted.sessionId).flatMap(({ seats }) => seats.map(({ newSeatId }) => newSeatId)))
          }
          onMove={(ticketId, seatId) => onSeatingChange(moveTo(groups, seating, ticketId, seatId))}
          onClose={() => setAdjusting(undefined)}
        />
      )}
    </section>
  );
}

function AdjustButton({ group, onAdjust }: { group: ReassignedGroup; onAdjust: (ticketId: number) => void }) {
  return (
    <Button
      variant="tertiary"
      size="medium"
      aria-label={`${group.number.replace("...", "…")} ${formatSession(group.session)} 좌석 조정`}
      onClick={() => onAdjust(group.seats[0].ticketId)}
    >
      조정
    </Button>
  );
}
