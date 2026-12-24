"use client";

import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { CalendarX } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { formatDotPeriod } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { EVENT_CATEGORIES, eventPreviewPage, organizerDossierPage } from "@/shared/navigation/adminPages";
import { Badge } from "@/shared/ui/Badge";
import { ButtonLink } from "@/shared/ui/Button";
import { Chip } from "@/shared/ui/Chip";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormDialog } from "@/shared/ui/FormDialog";
import { PageHeader } from "@/shared/ui/PageHeader";
import { RowMenu } from "@/shared/ui/RowMenu";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import {
  EVENTS_KEY,
  getEvents,
  restoreEventPage,
  takeDownEventPage,
  type AdminEventList,
  type AdminEventListItem,
  type EventFilter,
} from "./directoryApi";
import { Pager } from "./Pager";
import { SearchForm } from "./SearchForm";

const COLUMNS = [
  { label: "행사" },
  { label: "상태", width: "w-[190px]" },
  { label: "공개", width: "w-[120px]" },
  { label: "기간", width: "w-[210px]" },
  { label: "메뉴", hidden: true, width: "w-[64px]" },
];

const FILTERS: readonly { filter: EventFilter; name: string; count: keyof AdminEventList["counts"] }[] = [
  { filter: "ALL", name: "전체", count: "all" },
  { filter: "ON_SALE", name: "판매 중", count: "onSale" },
  { filter: "SALES_PAUSED", name: "판매 중단", count: "salesPaused" },
  { filter: "TAKEN_DOWN", name: "내린 페이지", count: "takenDown" },
  { filter: "OTHER_CATEGORY", name: "기타 카테고리", count: "otherCategory" },
];

const VISIBILITIES: Record<AdminEventListItem["visibility"], string> = {
  PUBLIC: "전체 공개",
  LINK_ONLY: "링크만",
  PASSWORD_PROTECTED: "암호 보호",
};

/** 행사 목록 — 비공개 행사까지 모두 보고, 문제가 있는 페이지를 내린다 */
export function EventDirectory() {
  const [search, setSearch] = useState<{ filter: EventFilter; keyword: string; page: number }>({ filter: "ALL", keyword: "", page: 1 });
  /** 페이지를 내리거나 다시 올리려는 행사 */
  const [changing, setChanging] = useState<AdminEventListItem>();
  const events = useQuery({ queryKey: [...EVENTS_KEY, search], queryFn: () => getEvents(search), placeholderData: keepPreviousData });

  return (
    <>
      <PageHeader
        title="행사"
        description="비공개 행사까지 모두 보입니다"
        actions={
          <ButtonLink href={EVENT_CATEGORIES.href} variant="secondary" size="medium">
            기타 카테고리
          </ButtonLink>
        }
      />
      <div className="flex flex-col gap-xl">
        <SearchForm label="행사 이름 · 주최자 이름" clearable onSearch={(keyword) => setSearch({ ...search, keyword, page: 1 })} />
        <QueryView query={events}>
          {(list) => (
            <>
              <div className="flex flex-wrap gap-x-xs">
                {FILTERS.map(({ filter, name, count }) => (
                  <Chip key={filter} selected={search.filter === filter} onClick={() => setSearch({ ...search, filter, page: 1 })}>
                    {name} {formatNumber(list.counts[count])}
                  </Chip>
                ))}
              </div>
              {list.events.length === 0 ? (
                <EmptyState icon={CalendarX} title="해당하는 행사가 없습니다" />
              ) : (
                <Table label="행사" columns={COLUMNS}>
                  {list.events.map((event) => (
                    <EventRow key={event.eventId} event={event} onChangePage={() => setChanging(event)} />
                  ))}
                </Table>
              )}
              <Pager page={search.page} pageSize={list.pageSize} total={list.total} onChange={(page) => setSearch({ ...search, page })} />
            </>
          )}
        </QueryView>
      </div>
      {changing && <PageDialog key={changing.eventId} event={changing} onClose={() => setChanging(undefined)} />}
    </>
  );
}

function EventRow({ event, onChangePage }: { event: AdminEventListItem; onChangePage: () => void }) {
  const { publicAddress, title, organizerId, organizerName, status, visibility, genreName, takenDown, firstDate, lastDate } = event;
  // 작성 중인 행사는 아직 페이지가 없다
  const published = status !== "DRAFT";
  return (
    <TableRow>
      <TableCell primary caption={[organizerName, genreName && `기타: ${genreName}`].filter(Boolean).join(" · ")}>
        <Link href={eventPreviewPage(publicAddress)} className="hover:underline">
          {title}
        </Link>
      </TableCell>
      <TableCell>
        <span className="inline-flex gap-2xs">
          <Badge tone={EVENT_STATUSES[status].tone}>{EVENT_STATUSES[status].name}</Badge>
          {takenDown && <Badge tone="danger">페이지 내림</Badge>}
        </span>
      </TableCell>
      <TableCell>{VISIBILITIES[visibility]}</TableCell>
      <TableCell>{firstDate && lastDate ? formatDotPeriod(firstDate, lastDate) : "미정"}</TableCell>
      <TableCell align="end">
        <RowMenu
          label={`${title} 메뉴`}
          items={[
            { label: "행사 화면 보기", href: eventPreviewPage(publicAddress) },
            { label: "주최자 상세", href: organizerDossierPage(organizerId) },
            ...(takenDown ? [{ label: "페이지 다시 올리기", onSelect: onChangePage }] : []),
            ...(published && !takenDown ? [{ label: "페이지 내리기", onSelect: onChangePage }] : []),
          ]}
        />
      </TableCell>
    </TableRow>
  );
}

/** 행사 페이지 내리기와 다시 올리기 (docs/01 "행사 페이지 내리기") */
function PageDialog({ event: { eventId, title, takenDown }, onClose }: { event: AdminEventListItem; onClose: () => void }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const finish = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: EVENTS_KEY });
    showToast(message, "success");
  };

  if (takenDown) {
    return (
      <FormDialog
        title={`${title} 페이지를 다시 올릴까요?`}
        submitLabel="다시 올리기"
        onClose={onClose}
        onSubmit={async () => {
          await restoreEventPage(eventId);
          await finish("행사 페이지를 다시 올렸습니다");
        }}
      >
        {() => <p>누구나 다시 볼 수 있습니다. 판매는 멈춘 그대로이고 주최자가 재개합니다.</p>}
      </FormDialog>
    );
  }
  return (
    <FormDialog
      title={`${title} 페이지를 내릴까요?`}
      submitLabel="페이지 내리기"
      onClose={onClose}
      onSubmit={async (values) => {
        await takeDownEventPage(eventId, textOf(values, "reason").trim());
        await finish("행사 페이지를 내렸습니다");
      }}
    >
      {(fieldErrors) => (
        <>
          <p>판매도 함께 멈춥니다. 이미 산 표는 그대로 쓸 수 있고 환불하지 않습니다. 남은 공연이 있으면 산 분에게 알립니다.</p>
          <TextArea name="reason" label="사유" helper="운영진에게 이메일로 갑니다" error={fieldErrors.reason} />
        </>
      )}
    </FormDialog>
  );
}
