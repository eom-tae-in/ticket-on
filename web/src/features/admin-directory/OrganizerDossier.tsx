"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import type { ReactNode } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { formatPastDate, formatPeriod } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { ORGANIZERS } from "@/shared/navigation/adminPages";
import { organizerPageHref, staffProfileHref } from "@/shared/organizer/publicPages";
import { STAFF_ROLE_NAMES } from "@/shared/organizer/staffRole";
import { Badge } from "@/shared/ui/Badge";
import { ButtonLink } from "@/shared/ui/Button";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import { getOrganizerDossier, ORGANIZERS_KEY, resetOrganizerLogo, type OrganizerDossier as Dossier } from "./directoryApi";
import { organizerStatusOf } from "./organizerStatus";
import { SuspensionPanel } from "./SuspensionPanel";

export function organizerDossierKey(organizerId: number) {
  return [...ORGANIZERS_KEY, organizerId];
}

/** 주최자 상세 — 이력을 보고 정지 단계를 정한다 */
export function OrganizerDossier({ organizerId }: { organizerId: number }) {
  const dossier = useQuery({ queryKey: organizerDossierKey(organizerId), queryFn: () => getOrganizerDossier(organizerId) });
  return (
    <QueryView query={dossier}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={<Breadcrumb parent={ORGANIZERS} current={data.summary.name} />}
            title={data.summary.name}
            description={describe(data)}
            actions={
              // 승인 전과 영구 정지한 주최자의 페이지는 열리지 않는다
              (data.summary.status === "ACTIVE" || data.summary.status === "CLOSED") && (
                <ButtonLink href={organizerPageHref(organizerId)} variant="secondary" size="medium">
                  주최자 페이지 보기
                </ButtonLink>
              )
            }
          />
          <TwoColumns main={<History dossier={data} />} side={<SuspensionPanel organizerId={organizerId} status={data.summary.status} />} />
        </>
      )}
    </QueryView>
  );
}

function describe({ summary, type, approvedOn, closedOn, reports }: Dossier): string {
  return [
    organizerStatusOf(summary).name,
    type && (type === "GROUP" ? "단체" : "개인"),
    summary.businessStatus === "BUSINESS" ? "사업자" : "비사업자",
    approvedOn && `${formatPastDate(approvedOn)} 승인`,
    closedOn && `${formatPastDate(closedOn)} 닫힘`,
    `진행 중 행사 ${formatNumber(summary.ongoingEvents)}`,
    `신고 ${formatNumber(reports)}건`,
  ]
    .filter(Boolean)
    .join(" · ");
}

function History({ dossier }: { dossier: Dossier }) {
  const { events, cancellations, ownershipChanges, nameChanges, receivables, operations } = dossier;
  return (
    <div className="flex flex-col gap-xl">
      <PublicProfile dossier={dossier} />
      <Records title="운영진" empty="운영진이 없습니다">
        {dossier.staff.map(({ staffAccountId, nickname, email, role, startedOn, endedOn }) => (
          <Record
            key={`${staffAccountId}-${startedOn}-${role}`}
            title={
              <Link href={staffProfileHref(staffAccountId)} className="hover:underline">
                {nickname}
              </Link>
            }
            badge={<Badge tone={role === "OWNER" ? "brand" : "neutral"}>{STAFF_ROLE_NAMES[role]}</Badge>}
            detail={[email, `${formatPastDate(startedOn)} – ${endedOn ? formatPastDate(endedOn) : ""}`].filter(Boolean).join(" · ")}
          />
        ))}
      </Records>
      <Records title="행사" empty="만든 행사가 없습니다">
        {events.map(({ eventId, title, status, firstDate, lastDate }) => (
          <Record
            key={eventId}
            title={title}
            badge={<Badge tone={EVENT_STATUSES[status].tone}>{EVENT_STATUSES[status].name}</Badge>}
            detail={firstDate && lastDate ? formatPeriod(firstDate, lastDate) : "날짜 미정"}
          />
        ))}
      </Records>
      <Records title="취소 이력" empty="취소한 적이 없습니다">
        {cancellations.map((cancellation) => (
          <Record
            key={`${cancellation.eventId}-${cancellation.occurredAt}`}
            title={`${cancellation.eventTitle} · 회차 ${cancellation.sessions}건`}
            badge={
              <>
                {cancellation.forceMajeure && <Badge tone="warning">불가항력</Badge>}
                {cancellation.byAdmin && <Badge>관리자가 취소</Badge>}
              </>
            }
            detail={`${formatPastDate(cancellation.occurredAt)} · ${cancellation.reason}`}
          />
        ))}
      </Records>
      <Records title="소유자와 이름 변경" empty="바꾼 적이 없습니다">
        {[
          ...ownershipChanges.map(({ previousOwner, newOwner, byClaim, changedAt }) => ({
            at: changedAt,
            title: `소유자 ${previousOwner} → ${newOwner}`,
            note: byClaim ? "이전 신청으로 바뀜" : "소유자가 넘김",
          })),
          ...nameChanges.map(({ previousName, newName, changedAt }) => ({
            at: changedAt,
            title: `이름 ${previousName} → ${newName}`,
            note: undefined,
          })),
        ]
          .toSorted((left, right) => right.at.localeCompare(left.at))
          .map(({ at, title, note }) => (
            <Record key={`${at}-${title}`} title={title} detail={[formatPastDate(at), note].filter(Boolean).join(" · ")} />
          ))}
      </Records>
      <Records title="미수금" empty="미수금이 없습니다">
        {receivables.map(({ receivableId, eventTitle, amount, open, arisenOn }) => (
          <Record
            key={receivableId}
            title={`${eventTitle} · ${formatWon(amount)}`}
            badge={<Badge tone={open ? "danger" : "neutral"}>{open ? "내지 않음" : "정리됨"}</Badge>}
            detail={`${formatPastDate(arisenOn)} 발생`}
          />
        ))}
      </Records>
      <Records title="운영진이 한 일" empty="기록이 없습니다">
        {operations.map(({ nickname, summary, operatedAt }) => (
          <Record key={`${operatedAt}-${summary}`} title={summary} detail={`${formatPastDate(operatedAt)} · ${nickname}`} />
        ))}
      </Records>
    </div>
  );
}

function PublicProfile({ dossier: { summary, introduction, logoUrl } }: { dossier: Dossier }) {
  const queryClient = useQueryClient();
  const showToast = useToast();
  const { submit, pending, formError } = useSubmit(async () => {
    await resetOrganizerLogo(summary.organizerId);
    await queryClient.invalidateQueries({ queryKey: organizerDossierKey(summary.organizerId) });
    showToast("로고를 지웠습니다", "success");
  });
  return (
    <Card title="공개 정보">
      <FactBox>
        <SummaryRow label="소유자 이메일" wrap>
          {summary.ownerEmail ?? "없음"}
        </SummaryRow>
        <SummaryRow label="소개" wrap>
          <span className="break-words whitespace-pre-wrap">{introduction || "없음"}</span>
        </SummaryRow>
        <SummaryRow label="로고">
          {logoUrl ? (
            // eslint-disable-next-line @next/next/no-img-element -- 서버가 준 주소라 next/image로 줄일 수 없다
            <img src={logoUrl} alt={`${summary.name} 로고`} className="size-control-lg rounded-md object-cover" />
          ) : (
            "없음"
          )}
        </SummaryRow>
      </FactBox>
      <FormError error={formError} />
      {logoUrl && (
        <div className="flex justify-end">
          <ConfirmedButton label="로고 초기화" title="로고를 지울까요?" variant="secondary" pending={pending} onConfirm={() => submit()}>
            부적절한 로고일 때만 지웁니다. 운영진 전원에게 이메일로 알립니다.
          </ConfirmedButton>
        </div>
      )}
    </Card>
  );
}

function Records({ title, empty, children }: { title: string; empty: string; children: ReactNode[] }) {
  return (
    <Card title={title}>
      {children.length === 0 ? (
        <p className="text-body-medium text-text-secondary">{empty}</p>
      ) : (
        <ul tabIndex={0} aria-label={title} className="flex max-h-[320px] flex-col divide-y divide-border-subtle overflow-y-auto">{children}</ul>
      )}
    </Card>
  );
}

function Record({ title, badge, detail }: { title: ReactNode; badge?: ReactNode; detail: string }) {
  return (
    <li className="flex flex-col gap-2xs py-sm first:pt-0 last:pb-0">
      <div className="flex flex-wrap items-center gap-xs">
        <span className="text-label-medium break-words text-text-primary">{title}</span>
        {badge}
      </div>
      <span className="text-caption break-words text-text-secondary">{detail}</span>
    </li>
  );
}
