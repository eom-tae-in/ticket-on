"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleCheck } from "lucide-react";
import Link from "next/link";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { formatMonthDayWeekday, koreanToday } from "@/shared/lib/koreanTime";
import { formatBalance } from "@/shared/lib/money";
import { settlementReviewPage } from "@/shared/navigation/adminPages";
import { Badge } from "@/shared/ui/Badge";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { getSettlements, SETTLEMENTS_KEY, type SettlementListItem } from "./operationsApi";

const COLUMNS = [
  { label: "행사" },
  { label: "종료", width: "w-[140px]" },
  { label: "기한", width: "w-[200px]" },
  { label: "정산액", align: "end", width: "w-[150px]" },
  { label: "상태", width: "w-[140px]" },
] as const;

/** 정산 완료 처리 — 끝난 행사의 돈을 보내고 표시한다 */
export function SettlementList() {
  const settlements = useQuery({ queryKey: SETTLEMENTS_KEY, queryFn: getSettlements, refetchOnMount: "always" });
  const today = koreanToday();
  return (
    <QueryView query={settlements}>
      {(items) => (
        <>
          <PageHeader title="정산 완료 처리" description={`대기 ${items.length}건 · 기한이 가까운 순`} />
          {items.length === 0 ? (
            <EmptyState icon={CircleCheck} title="정산할 행사가 없습니다" />
          ) : (
            <Table label="정산할 행사" columns={COLUMNS}>
              {items.map((item) => (
                <SettlementRow key={item.eventId} item={item} today={today} />
              ))}
            </Table>
          )}
        </>
      )}
    </QueryView>
  );
}

function SettlementRow({ item, today }: { item: SettlementListItem; today: string }) {
  const { eventId, eventTitle, organizerName, endedOn, cancelled, dueDate, highlighted, balance, compensationUndecided, held } = item;
  const overdue = dueDate < today;
  return (
    <TableRow>
      <TableCell primary caption={organizerName}>
        <Link href={settlementReviewPage(eventId)} className="hover:underline">
          {eventTitle}
        </Link>
      </TableCell>
      <TableCell>
        {formatMonthDayWeekday(endedOn)}
        {cancelled && " 취소"}
      </TableCell>
      <TableCell>
        <span
          className={classNames(
            (overdue || highlighted) && "text-label-medium",
            overdue ? "text-text-danger" : highlighted && "text-text-warning",
          )}
        >
          {formatMonthDayWeekday(dueDate)}
          {overdue && " · 기한 지남"}
        </span>
      </TableCell>
      <TableCell align="end">{formatBalance(balance)}</TableCell>
      <TableCell>
        {held ? (
          <Badge tone="danger">정산 보류</Badge>
        ) : compensationUndecided ? (
          <Badge tone="warning">배상 확인 중</Badge>
        ) : (
          <Badge>대기</Badge>
        )}
      </TableCell>
    </TableRow>
  );
}
