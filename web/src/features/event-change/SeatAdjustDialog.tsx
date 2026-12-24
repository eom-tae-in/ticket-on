"use client";

import type { ReassignedGroup } from "@/shared/event/ReassignmentTable";
import { formatSession } from "@/shared/lib/sessionTime";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { Select } from "@/shared/ui/Select";
import type { ZoneSeats } from "./eventChangeApi";

type SeatAdjustDialogProps = {
  group: ReassignedGroup;
  zones: readonly ZoneSeats[];
  /** 그 회차에서 다른 티켓이 앉은 자리 */
  takenSeatIds: ReadonlySet<number>;
  onMove: (ticketId: number, seatId: number) => void;
  onClose: () => void;
};

/** 좌석 조정 — 한 예매 건의 자리를 고른다. 이미 다른 분이 앉은 자리를 고르면 서로 바꾼다 */
export function SeatAdjustDialog({ group, zones, takenSeatIds, onMove, onClose }: SeatAdjustDialogProps) {
  const seats = zones.find(({ zoneName }) => zoneName === group.zoneName)?.seats ?? [];
  return (
    <Dialog
      open
      title="좌석 조정"
      onClose={onClose}
      actions={
        <Button size="medium" onClick={onClose}>
          마치기
        </Button>
      }
    >
      <div className="flex flex-col gap-md">
        <p>
          {group.invitation ? "초대권" : "예매"} {group.number.replace("...", "…")} · {formatSession(group.session)} · {group.zoneName}. 다른 분의
          자리를 고르면 서로 바꿉니다.
        </p>
        {group.seats.map(({ ticketId, oldSeat, newSeatId }) => (
          <Select
            key={ticketId}
            size="medium"
            label={`${oldSeat}에서 옮길 자리`}
            value={String(newSeatId)}
            options={seats.map(({ seatId, label }) => ({
              value: String(seatId),
              label: seatId !== newSeatId && takenSeatIds.has(seatId) ? `${label} (바꾸기)` : label,
            }))}
            onChange={(event) => onMove(ticketId, Number(event.target.value))}
          />
        ))}
      </div>
    </Dialog>
  );
}
