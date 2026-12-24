"use client";

import { useState, type ReactNode } from "react";
import type { components } from "@/shared/api/schema";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { Button } from "@/shared/ui/Button";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { summarizeSeatLabels } from "./seatLabels";

export type Reassignment = components["schemas"]["ReassignmentResponse"];
export type ReassignedGroup = Reassignment["groups"][number];

/** 먼저 보이는 줄 수 */
const FIRST_GROUPS = 10;

const BOOKING: Column = { label: "예매" };
const SESSION: Column = { label: "회차" };
const SEATS: readonly Column[] = [{ label: "지금 좌석" }, { label: "새 좌석" }];

type ReassignmentTableProps = {
  groups: readonly ReassignedGroup[];
  /** 줄마다의 버튼. 있으면 버튼이 표 밖으로 밀리지 않게 회차를 예매 아래에 적는다 */
  action?: (group: ReassignedGroup) => ReactNode;
};

/** 좌석 재배정 — 예매 건과 초대권마다 옮겨 갈 자리. 주최자가 신청할 때와 관리자가 승인할 때 같은 표를 본다 */
export function ReassignmentTable({ groups, action }: ReassignmentTableProps) {
  const [showsAll, setShowsAll] = useState(false);
  const shown = showsAll ? groups : groups.slice(0, FIRST_GROUPS);

  return (
    <div className="flex flex-col gap-sm">
      <Table label="좌석 재배정" columns={action ? [BOOKING, ...SEATS, { label: "조정", hidden: true, width: "w-[80px]" }] : [BOOKING, SESSION, ...SEATS]}>
        {shown.map((group) => (
          <TableRow key={group.seats[0].ticketId}>
            <TableCell primary caption={action && formatSession(group.session)}>
              <span className="whitespace-nowrap">
                {group.invitation ? "초대권" : "예매"} {group.number.replace("...", "…")} {group.seats.length}장
              </span>
            </TableCell>
            {!action && <TableCell>{formatSession(group.session)}</TableCell>}
            <TableCell>
              {group.zoneName} {summarizeSeatLabels(group.seats.map(({ oldSeat }) => oldSeat))}
            </TableCell>
            <TableCell>
              {group.zoneName} {summarizeSeatLabels(group.seats.map(({ newSeat }) => newSeat))}
            </TableCell>
            {action && <TableCell align="end">{action(group)}</TableCell>}
          </TableRow>
        ))}
      </Table>
      {shown.length < groups.length && (
        <Button variant="secondary" size="medium" fullWidth onClick={() => setShowsAll(true)}>
          {formatNumber(groups.length)}건 모두 보기
        </Button>
      )}
    </div>
  );
}
