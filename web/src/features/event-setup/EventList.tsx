"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarPlus, EllipsisVertical } from "lucide-react";
import Link from "next/link";
import { useState, type ReactNode } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import { formatMonthDay, formatPeriod, formatRecentTime, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { QueryView } from "@/shared/layout/QueryView";
import { bookingStatusPage, checkinSetupPage, entryStatusPage, eventSettingsPage, invitationsPage } from "@/shared/navigation/organizerPages";
import { Badge } from "@/shared/ui/Badge";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { PageHeader } from "@/shared/ui/PageHeader";
import { ProgressBar } from "@/shared/ui/ProgressBar";
import { Table, TableCell, TableRow, type Column } from "@/shared/ui/Table";
import { DeleteEventDialog } from "./DeleteEventDialog";
import { DuplicateDialog } from "./DuplicateDialog";
import { eventListKey, getEventList, type DraftEvent, type EventListData, type ListedEvent } from "./eventSetupApi";
import { NEW_EVENT_ID, SETUP_STEPS, setupPage, stepIndexOf } from "./setupSteps";

/** 내 행사 — 작성 중, 진행 중, 지난 행사 */
export function EventList({ organizerId }: { organizerId: string }) {
  const events = useQuery({ queryKey: eventListKey(organizerId), queryFn: () => getEventList(Number(organizerId)) });
  return <QueryView query={events}>{(data) => <LoadedEventList organizerId={organizerId} events={data} />}</QueryView>;
}

function LoadedEventList({ organizerId, events }: { organizerId: string; events: EventListData }) {
  const [duplicating, setDuplicating] = useState<{ eventId?: number }>();
  const { drafts, inProgress, past } = events;
  const openDrafts = drafts.filter(({ folded }) => !folded);
  const foldedDrafts = drafts.filter(({ folded }) => folded);
  const createPage = setupPage(organizerId, NEW_EVENT_ID, "BASIC_INFORMATION");
  const isEmpty = drafts.length + inProgress.length + past.length === 0;

  if (isEmpty) {
    return (
      <>
        <PageHeader title="내 행사" />
        <EmptyState
          icon={CalendarPlus}
          title="아직 만든 행사가 없습니다"
          description="일곱 단계로 나눠 묻고, 적은 것은 자동으로 저장합니다."
          action={
            <ButtonLink href={createPage} size="medium">
              행사 만들기
            </ButtonLink>
          }
        />
      </>
    );
  }

  const tableProps = { organizerId, onDuplicate: (eventId: number) => setDuplicating({ eventId }) };
  return (
    <>
      <PageHeader
        title="내 행사"
        description={[`진행 중 ${inProgress.length}`, `작성 중 ${drafts.length}`, `지난 행사 ${past.length}`].join(" · ")}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setDuplicating({})}>
              행사 복제
            </Button>
            <ButtonLink href={createPage} size="medium">
              행사 만들기
            </ButtonLink>
          </>
        }
      />
      <div className="flex flex-col gap-3xl">
        {drafts.length > 0 && (
          <Section title="작성 중" note="자동 저장됩니다">
            {openDrafts.map((draft) => (
              <DraftCard key={draft.eventId} organizerId={organizerId} draft={draft} />
            ))}
            {foldedDrafts.length > 0 && (
              <details className="rounded-lg border border-border-default bg-bg-surface">
                <summary className="flex min-h-control-md cursor-pointer items-center px-xl py-xs text-body-medium text-text-secondary">
                  날짜가 모두 지난 행사 {foldedDrafts.length}개
                </summary>
                <p className="px-xl pb-sm text-body-small text-text-secondary">
                  지우지 않고 그대로 둡니다. 회차 날짜를 고치면 다시 위로 올라옵니다.
                </p>
                <div className="flex flex-col gap-sm px-xl pb-xl">
                  {foldedDrafts.map((draft) => (
                    <DraftCard key={draft.eventId} organizerId={organizerId} draft={draft} />
                  ))}
                </div>
              </details>
            )}
          </Section>
        )}
        {inProgress.length > 0 && (
          <Section title="진행 중">
            <EventTable label="진행 중" events={inProgress} {...tableProps} />
          </Section>
        )}
        {past.length > 0 && (
          <Section title="지난 행사" note="복제만 가능, 편집 불가">
            <EventTable label="지난 행사" events={past} {...tableProps} />
          </Section>
        )}
      </div>
      {duplicating && (
        <DuplicateDialog
          organizerId={organizerId}
          events={events}
          selectedEventId={duplicating.eventId}
          onClose={() => setDuplicating(undefined)}
        />
      )}
    </>
  );
}

function Section({ title, note, children }: { title: string; note?: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-sm">
      <div className="flex items-baseline gap-xs">
        <h2 className="text-heading-small text-text-primary">{title}</h2>
        {note && <p className="text-caption text-text-tertiary">{note}</p>}
      </div>
      {children}
    </section>
  );
}

function DraftCard({ organizerId, draft }: { organizerId: string; draft: DraftEvent }) {
  const { step, stepNumber, stepCount } = draft.wizardProgress;
  const [deleting, setDeleting] = useState(false);

  return (
    <article className="flex flex-wrap items-center justify-between gap-md rounded-lg border border-border-default bg-bg-surface p-xl">
      <div className="flex min-w-0 flex-col gap-xs">
        <h3 className="text-heading-small text-text-primary">{draft.title}</h3>
        <div className="w-[360px] max-w-full">
          <ProgressBar label={`${draft.title} 작성 진행`} value={stepNumber} max={stepCount} />
        </div>
        <p className="text-caption text-text-secondary">
          {stepNumber} / {stepCount}단계 · {SETUP_STEPS[stepIndexOf(step)].label}까지 · 마지막 수정 {formatRecentTime(draft.lastModifiedAt)}
        </p>
      </div>
      <div className="flex items-center gap-xs">
        <ButtonLink
          href={setupPage(organizerId, draft.eventId, draft.resumeStep)}
          aria-label={`${draft.title} 이어서 작성`}
          variant="secondary"
          size="medium"
        >
          이어서 작성
        </ButtonLink>
        <Menu
          label={`${draft.title} 메뉴`}
          align="end"
          items={[{ label: "삭제", onSelect: () => setDeleting(true) }]}
          trigger={(button) => (
            <IconButton {...button} label={`${draft.title} 메뉴`} icon={<EllipsisVertical aria-hidden className="size-icon-md" />} />
          )}
        />
      </div>
      {deleting && (
        <DeleteEventDialog
          path={{ organizerId: Number(organizerId), eventId: draft.eventId }}
          title={draft.title}
          onClose={() => setDeleting(false)}
        />
      )}
    </article>
  );
}

const COLUMNS: readonly Column[] = [
  { label: "행사" },
  { label: "상태", width: "w-[110px]" },
  { label: "기간", width: "w-[220px]" },
  { label: "판매", align: "end", width: "w-[130px]" },
  { label: "초대권", align: "end", width: "w-[90px]" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

type EventTableProps = { organizerId: string; label: string; events: ListedEvent[]; onDuplicate: (eventId: number) => void };

function EventTable({ organizerId, label, events, onDuplicate }: EventTableProps) {
  return (
    <Table label={label} columns={COLUMNS}>
      {events.map((event) => {
        const status = EVENT_STATUSES[event.status];
        return (
          <TableRow key={event.eventId}>
            <TableCell primary caption={[event.venueName, event.sessionCount > 0 && `${event.sessionCount}회차`].filter(Boolean).join(" · ")}>
              <Link href={bookingStatusPage(organizerId, event.eventId)} className="hover:text-text-brand hover:underline">
                {event.title}
              </Link>
            </TableCell>
            <TableCell>
              <Badge tone={status.tone}>{status.name}</Badge>
            </TableCell>
            <TableCell>{periodOf(event)}</TableCell>
            <TableCell align="end">
              {event.sellableCount > 0 ? `${formatNumber(event.soldCount)} / ${formatNumber(event.sellableCount)}` : "–"}
            </TableCell>
            <TableCell align="end">{formatNumber(event.invitedCount)}</TableCell>
            <TableCell align="end">
              <Menu
                label={`${event.title} 메뉴`}
                align="end"
                items={[
                  { label: "예매 현황", href: bookingStatusPage(organizerId, event.eventId) },
                  { label: "관계자석 · 초대권", href: invitationsPage(organizerId, event.eventId) },
                  { label: "입장 현황", href: entryStatusPage(organizerId, event.eventId) },
                  { label: "검표", href: checkinSetupPage(organizerId, event.eventId) },
                  { label: "설정", href: eventSettingsPage(organizerId, event.eventId) },
                  { label: "복제", onSelect: () => onDuplicate(event.eventId) },
                ]}
                trigger={(button) => (
                  <IconButton
                    {...button}
                    size="small"
                    label={`${event.title} 메뉴`}
                    icon={<EllipsisVertical aria-hidden className="size-icon-md" />}
                  />
                )}
              />
            </TableCell>
          </TableRow>
        );
      })}
    </Table>
  );
}

function periodOf({ status, firstDate, lastDate, bookingOpensAt }: ListedEvent): string {
  if (!firstDate || !lastDate) {
    return "–";
  }
  const period = formatPeriod(firstDate, lastDate);
  return status === "AWAITING_OPEN" && bookingOpensAt
    ? `${period} · 오픈 ${formatMonthDay(bookingOpensAt)} ${formatTime(bookingOpensAt)}`
    : period;
}
