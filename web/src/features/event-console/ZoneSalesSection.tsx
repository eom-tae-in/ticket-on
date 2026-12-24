"use client";

import { useState } from "react";
import { formatNumber } from "@/shared/lib/money";
import { Select } from "@/shared/ui/Select";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import { percentOf, scopeOptions, WHOLE_EVENT } from "./bookingStatusText";
import type { BookingStatus } from "./eventConsoleApi";

const COLUMNS: readonly Column[] = [
  { label: "구역", width: "min-w-[120px]" },
  { label: "판매", align: "end", width: "w-[112px]" },
  { label: "남은 자리", align: "end", width: "w-[88px]" },
  { label: "초대권", align: "end", width: "w-[80px]" },
  { label: "판매율", align: "end", width: "w-[80px]" },
];

/** 구역마다 몇 석이 팔리고 남았는지. 회차 하나만 골라 볼 수도 있다 */
export function ZoneSalesSection({ status }: { status: BookingStatus }) {
  const [scope, setScope] = useState(WHOLE_EVENT);
  const { zones } = status.sessions.find(({ sessionId }) => String(sessionId) === scope) ?? status;

  return (
    <section aria-label="구역별" className="flex flex-col gap-sm">
      <div className="flex flex-wrap items-end justify-between gap-sm">
        <h2 className="text-heading-small text-text-primary">구역별</h2>
        {status.sessions.length > 1 && (
          <div className="w-[200px]">
            <Select
              size="medium"
              label="구역별로 볼 회차"
              labelHidden
              value={scope}
              options={scopeOptions(status.sessions)}
              onChange={(event) => setScope(event.target.value)}
            />
          </div>
        )}
      </div>
      <Table label="구역별 판매" columns={COLUMNS}>
        {zones.map(({ zoneId, name, color, seats }) => (
          <TableRow key={zoneId}>
            <TableCell primary>
              <ZoneLegendItem color={color} name={name} />
            </TableCell>
            <TableCell align="end">
              {formatNumber(seats.soldCount)} / {formatNumber(seats.sellableCount)}
            </TableCell>
            <TableCell align="end">{formatNumber(seats.remainingCount)}</TableCell>
            <TableCell align="end">{formatNumber(seats.invitedCount)}</TableCell>
            <TableCell align="end">{percentOf(seats)}</TableCell>
          </TableRow>
        ))}
      </Table>
    </section>
  );
}
