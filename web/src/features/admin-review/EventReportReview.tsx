"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleCheck } from "lucide-react";
import Link from "next/link";
import { CONTENT_TARGETS } from "@/shared/event/contentTargets";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { formatSession } from "@/shared/lib/sessionTime";
import { eventPreviewPage, organizerDossierPage } from "@/shared/navigation/adminPages";
import { Badge } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { eventReportsKey, getEventReports, type EventReports } from "./adminReviewApi";
import { ReportActions } from "./ReportActions";
import { formatMoment } from "./TaskFrame";
import { WORK_QUEUE, WORK_QUEUE_PAGE } from "./workKinds";

const REASONS: Record<EventReports["reports"][number]["reason"], string> = {
  FALSE_INFORMATION: "허위 정보",
  INAPPROPRIATE_CONTENT: "부적절한 내용",
  SUSPECTED_FRAUD: "사기 의심",
  PERFORMANCE_DELAY: "공연 지연",
  PERFORMER_CHANGE: "출연자 변경",
};

/** 신고 처리 — 한 행사에 들어온 신고를 함께 보고 조치를 고른다 (docs/01 "신고") */
export function EventReportReview({ eventId }: { eventId: number }) {
  const reports = useQuery({ queryKey: eventReportsKey(eventId), queryFn: () => getEventReports(eventId) });
  return (
    <QueryView query={reports}>
      {(data) =>
        data ? (
          <ReviewView review={data} />
        ) : (
          <EmptyState
            icon={CircleCheck}
            title="기다리는 신고가 없습니다"
            description="다른 관리자가 먼저 처리했습니다."
            action={
              <ButtonLink href={WORK_QUEUE_PAGE} variant="secondary" size="medium">
                처리 목록으로
              </ButtonLink>
            }
          />
        )
      }
    </QueryView>
  );
}

function ReviewView({ review }: { review: EventReports }) {
  const reasons = [...new Set(review.reports.map(({ reason }) => REASONS[reason]))];
  return (
    <>
      <PageHeader
        breadcrumb={<Breadcrumb parent={WORK_QUEUE} current="신고" />}
        title={review.eventTitle}
        description={
          <>
            신고 {review.reports.length}건 · {reasons.join(", ")} · 주최자{" "}
            <Link href={organizerDossierPage(review.organizerId)} className="text-text-brand hover:underline">
              {review.organizerName}
            </Link>
          </>
        }
        actions={
          <ButtonLink href={eventPreviewPage(review.publicAddress)} variant="secondary" size="medium">
            행사 페이지 보기
          </ButtonLink>
        }
      />
      <TwoColumns
        main={
          <div className="flex flex-col gap-xl">
            {review.pageTakenDown && <Banner tone="warning" title="페이지를 내린 행사입니다" />}
            <Reports reports={review.reports} />
            <ChangeHistory review={review} />
          </div>
        }
        side={<ReportActions review={review} />}
      />
    </>
  );
}

function Reports({ reports }: { reports: EventReports["reports"] }) {
  return (
    <Card title="신고 내용">
      <ul className="flex flex-col divide-y divide-border-subtle">
        {reports.map((report) => (
          <li key={`${report.receivedAt}-${report.reporterEmail}`} className="flex flex-col gap-2xs py-sm first:pt-0 last:pb-0">
            <div className="flex flex-wrap items-center gap-xs text-caption text-text-secondary">
              <Badge tone="warning">{REASONS[report.reason]}</Badge>
              {formatMoment(report.receivedAt)} · {report.reporterEmail ?? "탈퇴한 관객"}
            </div>
            <p className="text-body-medium break-words whitespace-pre-wrap text-text-primary">
              {report.content ?? "적은 내용이 없습니다."}
            </p>
          </li>
        ))}
      </ul>
    </Card>
  );
}

function ChangeHistory({ review: { changes, performerNotices } }: { review: EventReports }) {
  const entries = [
    ...performerNotices.map((notice) => ({
      at: notice.announcedAt,
      title: `출연자 변경 알림 · ${formatSession({ date: notice.sessionDate, startTime: notice.startTime })}`,
      detail: notice.description,
      note: "예매자에게 알림",
    })),
    ...changes.map((change) => ({
      at: change.changedAt,
      title: [
        `${CONTENT_TARGETS[change.target]} 변경`,
        change.sessionDate && formatSession({ date: change.sessionDate, startTime: change.sessionStartTime }),
      ]
        .filter(Boolean)
        .join(" · "),
      // 포스터는 파일 이름이라 보여도 알 수 없다
      detail: change.target === "POSTER" ? undefined : `${change.before || "(비어 있음)"} → ${change.after || "(비어 있음)"}`,
      note: `${change.changedBy} · ${change.noticeSent ? "예매자에게 알림" : "알리지 않음"}`,
    })),
  ].toSorted((left, right) => right.at.localeCompare(left.at));

  return (
    <Card title="행사 변경 이력">
      {entries.length === 0 ? (
        <p className="text-body-medium text-text-secondary">판매를 시작한 뒤에 바꾼 것이 없습니다.</p>
      ) : (
        <ul className="flex flex-col divide-y divide-border-subtle">
          {entries.map((entry) => (
            <li key={`${entry.at}-${entry.title}`} className="flex flex-col gap-2xs py-sm first:pt-0 last:pb-0">
              <p className="text-label-medium text-text-primary">{entry.title}</p>
              {entry.detail && <p className="text-body-small break-words whitespace-pre-wrap text-text-primary">{entry.detail}</p>}
              <p className="text-caption text-text-secondary">
                {formatMoment(entry.at)} · {entry.note}
              </p>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
