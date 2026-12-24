"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { CalendarX2 } from "lucide-react";
import { useState } from "react";
import { useOpenCheckin } from "@/shared/checkin/useOpenCheckin";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { Button } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { ProgressBar } from "@/shared/ui/ProgressBar";
import { Select } from "@/shared/ui/Select";
import { StatCard } from "@/shared/ui/StatCard";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { getEntryStatus, type EntryStatus, type SessionEntryStatus } from "./eventConsoleApi";
import { EventConsoleFrame } from "@/shared/layout/EventConsoleFrame";

const REFRESH_MILLISECONDS = 30_000;

/** 입장 현황 — 행사 당일에 켜 두고 보는 숫자 */
export function EntryStatusTab({ event }: { event: EventPath }) {
  const [sessionId, setSessionId] = useState<number>();
  const status = useQuery({
    queryKey: [...eventPartKey(event, "entry-status"), sessionId],
    queryFn: () => getEntryStatus(event, sessionId),
    refetchInterval: REFRESH_MILLISECONDS,
    // 회차를 바꾸는 동안 앞 숫자를 두어 화면이 깜빡이지 않게 한다
    placeholderData: keepPreviousData,
  });
  const openCheckin = useOpenCheckin(event);

  return (
    <EventConsoleFrame
      event={event}
      tab="entries"
      note={status.data && noteOf(status.data)}
      action={
        <Button variant="secondary" size="medium" pending={openCheckin.pending} onClick={() => openCheckin.run()}>
          검표 화면 열기
        </Button>
      }
    >
      <QueryView query={status}>
        {({ sessions, selected }) =>
          selected ? (
            <div className="flex flex-col gap-xl">
              {sessions.length > 1 && (
                <div className="w-[240px] max-w-full">
                  <Select
                    label="회차"
                    size="medium"
                    value={selected.sessionId}
                    onChange={(change) => setSessionId(Number(change.currentTarget.value))}
                    options={sessions.map((session) => ({ value: String(session.sessionId), label: sessionName(session) }))}
                  />
                </div>
              )}
              <SessionStatus status={selected} />
            </div>
          ) : (
            <EmptyState icon={CalendarX2} title="볼 회차가 없습니다" description="취소된 회차는 나오지 않습니다." />
          )
        }
      </QueryView>
    </EventConsoleFrame>
  );
}

/** 8/29 (토) 19:00 2일차 */
function sessionName({ date, startTime, dayNumber }: EntryStatus["sessions"][number]): string {
  return [formatMonthDayWeekday(date), startTime, `${dayNumber}일차`].filter(Boolean).join(" ");
}

function noteOf({ sessions, selected, countedAt }: EntryStatus): string {
  const session = sessions.find(({ sessionId }) => sessionId === selected?.sessionId);
  return [session && sessionName(session), `${formatTime(countedAt)} 기준`].filter(Boolean).join(" · ");
}

const FORCED_COLUMNS: readonly Column[] = [{ label: "시각", width: "w-[120px]" }, { label: "입구", width: "w-[160px]" }, { label: "좌석" }];
const TICKETLESS_COLUMNS: readonly Column[] = [
  { label: "시각", width: "w-[120px]" },
  { label: "입구", width: "w-[140px]" },
  { label: "인원", align: "end", width: "w-[72px]" },
  { label: "사유" },
  { label: "처리한 운영진", width: "w-[200px]" },
];

function SessionStatus({ status }: { status: SessionEntryStatus }) {
  const mostAtEntrance = Math.max(1, ...status.entrances.map(({ enteredCount }) => enteredCount));

  return (
    <>
      <div className="grid gap-md md:grid-cols-3">
        <StatCard label="입장" value={`${formatNumber(status.enteredCount)}명`} caption={entryRateText(status)}>
          <ProgressBar label="예매 티켓 입장률" value={status.bookedEnteredCount} max={Math.max(1, status.bookedTicketCount)} />
        </StatCard>
        <StatCard
          label="티켓 없이 입장"
          value={`${formatNumber(status.ticketlessHeadCount)}명`}
          caption={`${status.ticketlessEntryCount}건 · 처리한 운영진 기록됨`}
        />
        <StatCard label="강제 통과" value={`${formatNumber(status.forcedCount)}건`} caption="중복 스캔을 밀고 들어간 건" />
      </div>
      <div className="grid items-start gap-xl lg:grid-cols-2">
        <Card title="입구별">
          {status.entrances.length > 0 ? (
            <ul className="flex flex-col gap-sm">
              {status.entrances.map(({ entranceId, name, enteredCount }) => (
                <li key={entranceId} className="flex items-center gap-md text-body-medium text-text-primary">
                  <span className="w-[36%] shrink-0 truncate">{name}</span>
                  <ProgressBar label={`${name} 입장`} value={enteredCount} max={mostAtEntrance} />
                  <span className="w-[72px] shrink-0 text-end tabular-nums">{formatNumber(enteredCount)}명</span>
                </li>
              ))}
            </ul>
          ) : (
            <NothingYet />
          )}
        </Card>
        <Card title={`시간대별 (${status.timelineIntervalMinutes}분)`}>
          {status.timeline.length > 0 ? <Timeline timeline={status.timeline} /> : <NothingYet />}
        </Card>
      </div>
      {status.recordsDeleted ? (
        <p className="text-body-small text-text-secondary">행사가 끝나고 30일이 지나 목록은 지워지고 숫자만 남았습니다.</p>
      ) : (
        <>
          {status.forcedEntries.length > 0 && (
            <section className="flex flex-col gap-md">
              <h2 className="text-heading-small text-text-primary">강제 통과</h2>
              <Table label="강제 통과" columns={FORCED_COLUMNS}>
                {status.forcedEntries.map(({ enteredAt, entranceName, ticketLabel }, index) => (
                  <TableRow key={index}>
                    <TableCell>{formatTime(enteredAt)}</TableCell>
                    <TableCell>{entranceName}</TableCell>
                    <TableCell>{ticketLabel}</TableCell>
                  </TableRow>
                ))}
              </Table>
            </section>
          )}
          {status.ticketlessEntries.length > 0 && (
            <section className="flex flex-col gap-md">
              <h2 className="text-heading-small text-text-primary">티켓 없이 입장</h2>
              <Table label="티켓 없이 입장" columns={TICKETLESS_COLUMNS}>
                {status.ticketlessEntries.map(({ enteredAt, entranceName, headCount, reason, staffNickname }, index) => (
                  <TableRow key={index}>
                    <TableCell>{formatTime(enteredAt)}</TableCell>
                    <TableCell>{entranceName}</TableCell>
                    <TableCell align="end">{headCount}</TableCell>
                    <TableCell>{reason}</TableCell>
                    <TableCell>{staffNickname}</TableCell>
                  </TableRow>
                ))}
              </Table>
            </section>
          )}
          <p className="text-caption text-text-secondary">
            목록에는 시각·입구·좌석(구역)만 나오고 누가 산 표인지는 나오지 않습니다. 입장 기록은 행사가 끝나고 30일 뒤 지워지고 숫자만 남습니다.
          </p>
        </>
      )}
    </>
  );
}

function entryRateText({ bookedTicketCount, bookedEnteredCount, bookedEntryRatePercent, invitedTicketCount, invitedEnteredCount }: SessionEntryStatus) {
  return [
    bookedEntryRatePercent === undefined
      ? "예매 티켓이 없습니다"
      : `예매 티켓 ${formatNumber(bookedTicketCount)}장 중 ${formatNumber(bookedEnteredCount)}장 (${bookedEntryRatePercent}%)`,
    invitedTicketCount > 0 && `초대권 ${formatNumber(invitedTicketCount)}장 중 ${formatNumber(invitedEnteredCount)}장`,
  ]
    .filter(Boolean)
    .join(" · ");
}

/** 막대마다 숫자와 시각을 함께 적는다 */
function Timeline({ timeline }: { timeline: SessionEntryStatus["timeline"] }) {
  const most = Math.max(1, ...timeline.map(({ enteredCount }) => enteredCount));
  return (
    <ol className="flex gap-xs overflow-x-auto">
      {timeline.map(({ startsAt, enteredCount }) => (
        <li key={startsAt} className="flex min-w-[40px] flex-1 flex-col items-center gap-2xs text-caption text-text-secondary tabular-nums">
          <span className="flex h-[120px] flex-col items-center justify-end gap-2xs">
            <span>{formatNumber(enteredCount)}</span>
            <span aria-hidden className="w-[28px] rounded-t-xs bg-bg-brand" style={{ height: `${(enteredCount / most) * 96}px` }} />
          </span>
          <span className="order-last">{formatTime(startsAt)}</span>
        </li>
      ))}
    </ol>
  );
}

function NothingYet() {
  return <p className="text-body-small text-text-secondary">아직 입장한 사람이 없습니다.</p>;
}
