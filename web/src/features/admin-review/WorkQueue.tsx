"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleCheck } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { addDays, formatLongMonthDay, formatMonthDayWeekday, formatTime, koreanToday } from "@/shared/lib/koreanTime";
import { Badge } from "@/shared/ui/Badge";
import { Chip } from "@/shared/ui/Chip";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { StatCard } from "@/shared/ui/StatCard";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { getWorkQueue, WORK_QUEUE_KEY, type WorkItem } from "./adminReviewApi";
import { taskPageOf, WORK_GROUPS, WORK_KINDS } from "./workKinds";

const COLUMNS = [
  { label: "유형", width: "w-[150px]" },
  { label: "대상" },
  { label: "요청", width: "w-[150px]" },
  { label: "기한", width: "w-[220px]" },
  { label: "상태", width: "w-[120px]" },
];

/** 관리자가 일을 받는 곳 — 아직 처리하지 않은 요청을 기한이 가까운 순으로 보인다 */
export function WorkQueue() {
  const queue = useQuery({ queryKey: WORK_QUEUE_KEY, queryFn: getWorkQueue });

  return <QueryView query={queue}>{(items) => <WorkQueueView items={items} today={koreanToday()} />}</QueryView>;
}

function WorkQueueView({ items, today }: { items: readonly WorkItem[]; today: string }) {
  const [group, setGroup] = useState<string>();
  const tomorrow = addDays(today, 1);
  const shown = items.filter(({ kind }) => !group || WORK_KINDS[kind].group === group).toSorted(byDueDate);
  const countOf = (name: string) => items.filter(({ kind }) => WORK_KINDS[kind].group === name).length;

  return (
    <>
      <PageHeader title="처리 목록" description={`${formatLongMonthDay(today)} 기준 · 기한이 가까운 순`} />
      <div className="flex flex-col gap-xl">
        <div className="flex flex-col gap-md md:flex-row">
          <StatCard
            label="오늘까지"
            value={`${items.filter(({ dueDate }) => dueDate && dueDate <= today).length}건`}
            caption="기한이 지난 것 포함"
          />
          <StatCard label="내일까지" value={`${items.filter(({ dueDate }) => dueDate === tomorrow).length}건`} caption="주최자 심사 기한" />
          <StatCard label="전체 대기" value={`${items.length}건`} caption="확인 필요 포함" />
        </div>
        <div className="flex flex-wrap gap-x-xs">
          <Chip selected={!group} onClick={() => setGroup(undefined)}>
            전체 {items.length}
          </Chip>
          {WORK_GROUPS.map((name) => (
            <Chip key={name} selected={group === name} onClick={() => setGroup(name)}>
              {name} {countOf(name)}
            </Chip>
          ))}
        </div>
        {shown.length === 0 ? (
          <EmptyState icon={CircleCheck} title="처리할 요청이 없습니다" />
        ) : (
          <Table label="처리할 요청" columns={COLUMNS}>
            {shown.map((item) => (
              <WorkRow key={`${item.kind}-${item.targetId}`} item={item} today={today} />
            ))}
          </Table>
        )}
      </div>
    </>
  );
}

function WorkRow({ item, today }: { item: WorkItem; today: string }) {
  const { name, tone } = WORK_KINDS[item.kind];
  const page = taskPageOf(item);

  return (
    <TableRow>
      <TableCell>
        <Badge tone={tone}>{name}</Badge>
      </TableCell>
      <TableCell primary>
        {page ? (
          <Link href={page} className="flex min-h-control-sm items-center hover:underline">
            {item.title}
          </Link>
        ) : (
          item.title
        )}
      </TableCell>
      <TableCell>
        {formatMonthDayWeekday(item.receivedAt)} {formatTime(item.receivedAt)}
      </TableCell>
      <TableCell>{item.dueDate ? <DueDate dueDate={item.dueDate} today={today} highlighted={item.highlighted} /> : "—"}</TableCell>
      <TableCell>
        {item.kind === "ORGANIZER_APPLICATION" ? <Badge tone="info">심사 중</Badge> : <Badge>대기</Badge>}
      </TableCell>
    </TableRow>
  );
}

function DueDate({ dueDate, today, highlighted }: { dueDate: string; today: string; highlighted: boolean }) {
  const urgent = dueDate <= today;
  const note = dueDate < today ? " · 기한 지남" : dueDate === today ? " · 오늘까지" : dueDate === addDays(today, 1) ? " · 내일까지" : "";

  return (
    <span className={classNames((urgent || highlighted) && "text-label-medium", urgent ? "text-text-danger" : highlighted && "text-text-warning")}>
      {formatMonthDayWeekday(dueDate)}
      {note}
    </span>
  );
}

/** 기한이 가까운 순. 기한이 없는 것은 뒤로 보내고 먼저 들어온 순으로 둔다 */
function byDueDate(left: WorkItem, right: WorkItem): number {
  const key = ({ dueDate, receivedAt }: WorkItem) => `${dueDate ?? "9999-12-31"} ${receivedAt}`;
  return key(left).localeCompare(key(right));
}
