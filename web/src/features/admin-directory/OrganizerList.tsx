"use client";

import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Building2 } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { organizerDossierPage } from "@/shared/navigation/adminPages";
import { Badge } from "@/shared/ui/Badge";
import { Chip } from "@/shared/ui/Chip";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { getOrganizers, ORGANIZERS_KEY, type OrganizerFilter, type OrganizerList as List, type OrganizerListItem } from "./directoryApi";
import { organizerStatusOf } from "./organizerStatus";
import { Pager } from "./Pager";
import { SearchForm } from "./SearchForm";

const COLUMNS = [
  { label: "주최자" },
  { label: "상태", width: "w-[130px]" },
  { label: "진행 중 행사", align: "end", width: "w-[120px]" },
  { label: "취소 이력", width: "w-[190px]" },
  { label: "미수금", align: "end", width: "w-[140px]" },
] as const;

const FILTERS: readonly { filter: OrganizerFilter; name: string; count: keyof List["counts"] }[] = [
  { filter: "ALL", name: "전체", count: "all" },
  { filter: "ACTIVE", name: "활동 중", count: "active" },
  { filter: "SUSPENDED", name: "정지", count: "suspended" },
  { filter: "CLOSED", name: "닫힘", count: "closed" },
  { filter: "WITH_RECEIVABLE", name: "미수금 있음", count: "withReceivable" },
];

/** 주최자 목록 — 승인된 적 있는 모든 주최자 */
export function OrganizerList() {
  const [search, setSearch] = useState<{ filter: OrganizerFilter; keyword: string; page: number }>({ filter: "ALL", keyword: "", page: 1 });
  const organizers = useQuery({
    queryKey: [...ORGANIZERS_KEY, search],
    queryFn: () => getOrganizers(search),
    placeholderData: keepPreviousData,
  });
  const counts = organizers.data?.counts;

  return (
    <>
      <PageHeader
        title="주최자"
        description={
          counts && `활동 중 ${formatNumber(counts.active)} · 정지 ${formatNumber(counts.suspended)} · 닫힘 ${formatNumber(counts.closed)}`
        }
      />
      <div className="flex flex-col gap-xl">
        <SearchForm label="주최자 이름 · 소유자 이메일" clearable onSearch={(keyword) => setSearch({ ...search, keyword, page: 1 })} />
        <QueryView query={organizers}>
          {(list) => (
            <>
              <div className="flex flex-wrap gap-x-xs">
                {FILTERS.map(({ filter, name, count }) => (
                  <Chip key={filter} selected={search.filter === filter} onClick={() => setSearch({ ...search, filter, page: 1 })}>
                    {name} {formatNumber(list.counts[count])}
                  </Chip>
                ))}
              </div>
              {list.organizers.length === 0 ? (
                <EmptyState icon={Building2} title="해당하는 주최자가 없습니다" />
              ) : (
                <Table label="주최자" columns={COLUMNS}>
                  {list.organizers.map((organizer) => (
                    <OrganizerRow key={organizer.organizerId} organizer={organizer} />
                  ))}
                </Table>
              )}
              <Pager page={search.page} pageSize={list.pageSize} total={list.total} onChange={(page) => setSearch({ ...search, page })} />
            </>
          )}
        </QueryView>
      </div>
    </>
  );
}

function OrganizerRow({ organizer }: { organizer: OrganizerListItem }) {
  const { organizerId, name, ownerEmail, businessStatus, ongoingEvents, cancelledSessions, cancelledEvents, receivable } = organizer;
  const status = organizerStatusOf(organizer);
  const cancelled = [cancelledEvents > 0 && `행사 ${cancelledEvents}건`, cancelledSessions > 0 && `회차 ${cancelledSessions}건`].filter(
    Boolean,
  );
  return (
    <TableRow>
      <TableCell primary caption={[ownerEmail, businessStatus === "BUSINESS" ? "사업자" : "비사업자"].filter(Boolean).join(" · ")}>
        <Link href={organizerDossierPage(organizerId)} className="hover:underline">
          {name}
        </Link>
      </TableCell>
      <TableCell>
        <Badge tone={status.tone}>{status.name}</Badge>
      </TableCell>
      <TableCell align="end">{formatNumber(ongoingEvents)}</TableCell>
      <TableCell>{cancelled.length > 0 ? cancelled.join(" · ") : "없음"}</TableCell>
      <TableCell align="end">{receivable > 0 ? formatWon(receivable) : "없음"}</TableCell>
    </TableRow>
  );
}
