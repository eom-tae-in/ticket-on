"use client";

import { EllipsisVertical } from "lucide-react";
import { useState } from "react";
import type { EventPath } from "@/shared/event/organizerEventApi";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useIsOwner } from "@/shared/organizer/useIsOwner";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { isUpcoming, percentOf, SESSION_STATES } from "./bookingStatusText";
import { sessionChangeItems } from "./changeMenus";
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
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

type SessionSalesListProps = { event: EventPath; sessions: readonly SessionSales[] };

/** 회차마다 몇 석이 팔렸는지 — 데스크톱은 표, 폰은 다가오는 회차부터 보이는 목록 */
export function SessionSalesList({ event, sessions }: SessionSalesListProps) {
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
              <TableCell align="end">
                <SessionMenu event={event} session={session} size="small" />
              </TableCell>
            </TableRow>
          ))}
        </Table>
      </div>
      <PhoneList event={event} sessions={sessions} />
      <p className="text-caption text-text-secondary">판매 가능 좌석은 회차마다 관계자석을 뺀 수입니다. 결제 대기 건은 세지 않습니다.</p>
    </section>
  );
}

/** 그 회차를 알리거나 옮기거나 취소하는 메뉴. 할 수 있는 것이 없으면 두지 않는다 */
function SessionMenu({ event, session, size }: { event: EventPath; session: SessionSales; size: "small" | "medium" }) {
  const isOwner = useIsOwner(event.organizerId);
  const items = sessionChangeItems(event, session, isOwner);
  const label = `${formatSession(session)} 회차 메뉴`;

  return (
    items.length > 0 && (
      <Menu
        label={label}
        align="end"
        items={items}
        trigger={(button) => (
          <IconButton {...button} size={size} label={label} icon={<EllipsisVertical aria-hidden className="size-icon-md" />} />
        )}
      />
    )
  );
}

function PhoneList({ event, sessions }: SessionSalesListProps) {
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
            <div className="flex shrink-0 items-center gap-xs">
              <span className="text-body-medium text-text-secondary tabular-nums">{soldText(session)}</span>
              <SessionMenu event={event} session={session} size="medium" />
            </div>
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
