"use client";

import { useState } from "react";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { isUpcoming, percentOf, SESSION_STATES } from "./bookingStatusText";
import type { SessionSales } from "./eventConsoleApi";

/** 폰에서 먼저 보이는 회차 수 */
const FIRST_SESSIONS = 5;

const COLUMNS: readonly Column[] = [
  { label: "회차" },
  { label: "상태", width: "w-[104px]" },
  { label: "판매", align: "end", width: "w-[104px]" },
  { label: "초대권", align: "end", width: "w-[80px]" },
  { label: "입장", align: "end", width: "w-[80px]" },
  { label: "판매율", align: "end", width: "w-[80px]" },
];

/** 회차마다 몇 석이 팔렸는지 — 데스크톱은 표, 폰은 다가오는 회차부터 보이는 목록 */
export function SessionSalesList({ sessions }: { sessions: readonly SessionSales[] }) {
  return (
    <section aria-label="회차별" className="flex flex-col gap-sm">
      <h2 className="text-heading-small text-text-primary">회차별</h2>
      <div className="hidden md:block">
        <Table label="회차별 판매" columns={COLUMNS}>
          {sessions.map((session) => (
            <TableRow key={session.sessionId}>
              <TableCell primary caption={session.performers}>
                {formatSession(session)}
              </TableCell>
              <TableCell>
                <Badge tone={SESSION_STATES[session.state].tone}>{SESSION_STATES[session.state].name}</Badge>
              </TableCell>
              <TableCell align="end">{soldText(session)}</TableCell>
              <TableCell align="end">{formatNumber(session.seats.invitedCount)}</TableCell>
              <TableCell align="end">{session.enteredCount > 0 || session.state === "ENDED" ? formatNumber(session.enteredCount) : "–"}</TableCell>
              <TableCell align="end">{percentOf(session.seats)}</TableCell>
            </TableRow>
          ))}
        </Table>
      </div>
      <PhoneList sessions={sessions} />
      <p className="text-caption text-text-secondary">판매 가능 좌석은 회차마다 관계자석을 뺀 수입니다. 결제 대기 건은 세지 않습니다.</p>
    </section>
  );
}

function PhoneList({ sessions }: { sessions: readonly SessionSales[] }) {
  const [showsAll, setShowsAll] = useState(false);
  const upcoming = sessions.filter(isUpcoming).slice(0, FIRST_SESSIONS);
  const shown = showsAll || upcoming.length === 0 ? sessions : upcoming;

  return (
    <div className="flex flex-col gap-sm md:hidden">
      <ul className="-mx-md bg-bg-surface">
        {shown.map((session) => (
          <li key={session.sessionId} className="flex min-h-[64px] items-center justify-between gap-md px-md py-xs">
            <div className="min-w-0">
              <p className="text-body-large text-text-primary">{formatSession(session)}</p>
              <p className="text-caption text-text-secondary">
                {[session.performers, session.state !== "ON_SALE" && SESSION_STATES[session.state].name].filter(Boolean).join(" · ")}
              </p>
            </div>
            <span className="shrink-0 text-body-medium text-text-secondary tabular-nums">{soldText(session)}</span>
          </li>
        ))}
      </ul>
      {shown.length < sessions.length && (
        <Button variant="secondary" size="medium" fullWidth onClick={() => setShowsAll(true)}>
          지난 회차·나머지 보기
        </Button>
      )}
    </div>
  );
}

function soldText({ seats: { soldCount, sellableCount } }: SessionSales): string {
  return `${formatNumber(soldCount)} / ${formatNumber(sellableCount)}`;
}
