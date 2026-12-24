"use client";

import { useQuery } from "@tanstack/react-query";
import type { ReactNode } from "react";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { EventConsoleFrame } from "@/shared/layout/EventConsoleFrame";
import { QueryView } from "@/shared/layout/QueryView";
import { formatPeriod } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { Badge, type BadgeTone } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { getEventSettlement, type EventSettlement, type SettlementDeduction } from "./settlementApi";
import { describeDeduction, describeSchedule, formatBalance, formatDeduction } from "./settlementText";

const STATES: Record<EventSettlement["state"], { name: string; tone: BadgeTone }> = {
  BEFORE_END: { name: "행사 진행 중", tone: "info" },
  PENDING: { name: "정산 대기", tone: "warning" },
  COMPLETED: { name: "정산 완료", tone: "success" },
};

/** 정산 — 얼마를 언제 받는지, 무엇이 빠졌는지 */
export function SettlementTab({ event }: { event: EventPath }) {
  const settlement = useQuery({ queryKey: eventPartKey(event, "settlement"), queryFn: () => getEventSettlement(event) });

  return (
    <EventConsoleFrame event={event} tab="settlement">
      <QueryView query={settlement}>{(loaded) => <SettlementContent settlement={loaded} />}</QueryView>
    </EventConsoleFrame>
  );
}

function SettlementContent({ settlement }: { settlement: EventSettlement }) {
  const schedule = describeSchedule(settlement);
  return (
    <div className="flex flex-col gap-xl">
      {settlement.openReceivable > 0 && (
        <Banner tone="warning" title={`미수금 ${formatWon(settlement.openReceivable)}`}>
          환불과 배상이 순매출보다 많았던 행사에서 생겼습니다. 다음 정산에서 자동으로 빼며, 미수금이 있으면 주최자를 닫을 수 없습니다.
        </Banner>
      )}
      <Banner tone="neutral" title={schedule.title}>
        {schedule.description}
      </Banner>
      {settlement.compensationUndecided && (
        <Banner tone="warning" title="불가항력 확인을 기다리는 취소가 있습니다">
          관리자가 배상 여부를 정하면 정산액이 바뀔 수 있고, 그 전에는 정산이 끝나지 않습니다.
        </Banner>
      )}
      <div className="grid items-start gap-xl lg:grid-cols-2">
        <SalesCard settlement={settlement} />
        <AmountsCard settlement={settlement} />
      </div>
      <SessionSales sessions={settlement.sessions} />
    </div>
  );
}

function SalesCard({ settlement: { amounts, soldTickets, invitedTickets } }: { settlement: EventSettlement }) {
  return (
    <Card title="판매 집계">
      <dl className="flex flex-col gap-2xs tabular-nums">
        <SummaryRow label={`총 판매액 (${formatNumber(soldTickets)}장)`}>{formatWon(amounts.sales)}</SummaryRow>
        <SummaryRow label="환불액 (취소 수수료 차감 후)">{formatDeduction(amounts.refunds)}</SummaryRow>
        <TotalRow label="순매출">{formatWon(amounts.netSales)}</TotalRow>
      </dl>
      <p className="text-caption text-text-secondary">
        총 판매액에는 뒤에 취소하거나 바꾼 표도 들어 있습니다.
        {invitedTickets > 0 && ` 초대권 ${formatNumber(invitedTickets)}장은 판매 수량에 넣지 않습니다.`}
      </p>
    </Card>
  );
}

function AmountsCard({ settlement }: { settlement: EventSettlement }) {
  const { amounts, deductions, state, firstDate, lastDate } = settlement;
  const compensations = deductions.filter(({ cause }) => cause !== "PERFORMANCE_DELAY");
  const delays = deductions.filter(({ cause }) => cause === "PERFORMANCE_DELAY");
  const { name, tone } = STATES[state];
  return (
    <Card title="정산 내역">
      <dl className="flex flex-col gap-2xs tabular-nums">
        {firstDate && lastDate && (
          <SummaryRow label="대상 기간">{formatPeriod(firstDate, lastDate)}</SummaryRow>
        )}
        <SummaryRow label="순매출">{formatWon(amounts.netSales)}</SummaryRow>
        <DeductionRows label="배상" deductions={compensations} />
        <DeductionRows label="지연 환급" deductions={delays} />
        <SummaryRow label="수수료">{formatDeduction(amounts.fee)}</SummaryRow>
        <SummaryRow label="이전 미수금">{formatDeduction(amounts.previousReceivable)}</SummaryRow>
        <TotalRow label={state === "COMPLETED" ? "정산액" : "정산 예정액"}>{formatBalance(amounts.balance)}</TotalRow>
      </dl>
      {amounts.balance < 0 && (
        <p className="text-body-small text-text-secondary">
          {state === "COMPLETED" ? "모자란 돈은 미수금으로 남겼습니다." : "이대로 정산하면 모자란 돈이 미수금으로 남습니다."}
        </p>
      )}
      <p className="flex items-center gap-xs text-body-small text-text-secondary">
        상태 <Badge tone={tone}>{name}</Badge>
      </p>
    </Card>
  );
}

/** 까닭마다 한 줄. 없으면 0원 한 줄 */
function DeductionRows({ label, deductions }: { label: string; deductions: SettlementDeduction[] }) {
  if (deductions.length === 0) {
    return <SummaryRow label={label}>{formatDeduction(0)}</SummaryRow>;
  }
  return deductions.map((deduction) => (
    <SummaryRow key={deduction.cause} label={`${label} (${describeDeduction(deduction)})`}>
      {formatDeduction(deduction.amount)}
    </SummaryRow>
  ));
}

function TotalRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div className="mt-xs flex items-center justify-between gap-md border-t border-border-default pt-sm text-text-primary">
      <dt className="text-label-large">{label}</dt>
      <dd className="shrink-0 text-heading-small">{children}</dd>
    </div>
  );
}

const COLUMNS: readonly Column[] = [
  { label: "회차 · 구역" },
  { label: "판매", align: "end", width: "w-[64px]" },
  { label: "판매액", align: "end", width: "w-[120px]" },
];

/** 회차별 판매액과 그 안의 구역별 판매액 */
function SessionSales({ sessions }: { sessions: EventSettlement["sessions"] }) {
  if (sessions.length === 0) {
    return null;
  }
  return (
    <section aria-label="회차별 판매액" className="flex flex-col gap-sm">
      <h2 className="text-heading-small text-text-primary">회차별 판매액</h2>
      <Table label="회차별 · 구역별 판매액" columns={COLUMNS}>
        {sessions.flatMap((session) => [
          <TableRow key={session.sessionId}>
            <TableCell primary>
              <span className="inline-flex flex-wrap items-center gap-xs">
                {formatSession(session)}
                {session.cancelled && <Badge>취소</Badge>}
              </span>
            </TableCell>
            <TableCell align="end">{formatNumber(session.zones.reduce((count, zone) => count + zone.ticketCount, 0))}장</TableCell>
            <TableCell align="end" primary>
              <span className="whitespace-nowrap">{formatWon(session.amount)}</span>
            </TableCell>
          </TableRow>,
          ...session.zones.map((zone) => (
            <TableRow key={`${session.sessionId}-${zone.zoneId}`}>
              <TableCell>
                <span className="pl-md">{zone.name}</span>
              </TableCell>
              <TableCell align="end">{formatNumber(zone.ticketCount)}장</TableCell>
              <TableCell align="end">{formatWon(zone.amount)}</TableCell>
            </TableRow>
          )),
        ])}
      </Table>
      <p className="text-caption text-text-secondary">묶음권은 날짜마다의 몫으로 나눠 넣었습니다.</p>
    </section>
  );
}
