"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ReassignmentTable } from "@/shared/event/ReassignmentTable";
import { formatSessionPeriod } from "@/shared/event/sessionPeriod";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import {
  approveEventChange,
  eventChangeKey,
  getEventChangeReview,
  rejectEventChange,
  WORK_QUEUE_KEY,
  type EventChangeReview as Review,
} from "./adminReviewApi";
import { WORK_QUEUE_PAGE } from "./workKinds";

const NAMES: Record<Review["kind"], string> = { POSTPONEMENT: "연기", VENUE_CHANGE: "장소 변경" };

/** 연기 · 장소 변경 승인 */
export function EventChangeReview({ requestId }: { requestId: number }) {
  const review = useQuery({ queryKey: eventChangeKey(requestId), queryFn: () => getEventChangeReview(requestId) });
  return (
    <QueryView query={review}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={
              <nav aria-label="위치">
                <Link href={WORK_QUEUE_PAGE} className="hover:underline">
                  처리 목록
                </Link>
                {` / ${NAMES[data.kind]}`}
              </nav>
            }
            title={`${NAMES[data.kind]} 승인`}
            description={`${data.organizerName} · ${data.eventTitle}`}
          />
          <div className="flex max-w-[640px] flex-col gap-md">
            <Closed review={data} />
            <Card>
              <Changes review={data} />
              <p className="text-body-medium whitespace-pre-wrap text-text-primary">사유: {data.reason}</p>
              {data.reassignment.groups.length > 0 && <ReassignmentTable groups={data.reassignment.groups} />}
              {data.status === "REQUESTED" && <Decision review={data} />}
            </Card>
          </div>
        </>
      )}
    </QueryView>
  );
}

function Changes({ review: { venue, sessions, bookingTickets, invitationTickets, newFloorPlan } }: { review: Review }) {
  const tickets = [`예매 ${formatNumber(bookingTickets)}장`, invitationTickets > 0 && `초대권 ${formatNumber(invitationTickets)}장`];
  return (
    <dl className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md text-text-primary">
      {venue && (
        <>
          <SummaryRow label="지금" wrap>
            {venue.before.name} · {venue.before.address}
          </SummaryRow>
          <SummaryRow label="새 장소" wrap>
            {venue.after.name} · {venue.after.address}
          </SummaryRow>
          {venue.venueDetails && (
            <SummaryRow label="상세 안내" wrap>
              {venue.venueDetails}
            </SummaryRow>
          )}
        </>
      )}
      {sessions.map(({ sessionId, before, after }) => (
        <div key={sessionId} className="flex flex-col gap-xs">
          <SummaryRow label={venue ? "지금 일시" : "지금"} wrap>
            {formatSessionPeriod(before)}
          </SummaryRow>
          <SummaryRow label="새 일시" wrap>
            {formatSessionPeriod(after)}
          </SummaryRow>
        </div>
      ))}
      <SummaryRow label={newFloorPlan ? "공제가 면제되는 티켓" : "옮겨지는 티켓"}>{tickets.filter(Boolean).join(" · ")}</SummaryRow>
      <SummaryRow label="좌석">{newFloorPlan ? "새 배치도로 다시 배정" : "그대로"}</SummaryRow>
    </dl>
  );
}

function Closed({ review: { status, closedAt, rejectionReason } }: { review: Review }) {
  if (status === "REQUESTED") {
    return null;
  }
  const title = { APPROVED: "승인한 신청입니다", REJECTED: "반려한 신청입니다", WITHDRAWN: "주최자가 거둔 신청입니다" }[status];
  return (
    <Banner tone={status === "APPROVED" ? "success" : "neutral"} title={title}>
      {closedAt && (
        <p>
          {formatMonthDayWeekday(closedAt)} {formatTime(closedAt)} 처리
        </p>
      )}
      {rejectionReason && <p>사유: {rejectionReason}</p>}
    </Banner>
  );
}

function Decision({ review: { requestId, kind, bookingTickets, newFloorPlan, reassignment } }: { review: Review }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [confirming, setConfirming] = useState(false);
  /** 반려 사유. 반려를 누르기 전에는 없다 */
  const [reason, setReason] = useState<string>();

  async function finish(message: string) {
    await queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY });
    queryClient.removeQueries({ queryKey: eventChangeKey(requestId) });
    showToast(message, "success");
    router.push(WORK_QUEUE_PAGE);
  }
  const approve = useSubmit(async () => {
    setConfirming(false);
    await approveEventChange(requestId);
    await finish(`${NAMES[kind]}을 승인했습니다`.replace("연기을", "연기를"));
  });
  const reject = useSubmit(async (written: string) => {
    await rejectEventChange(requestId, written);
    await finish("신청을 반려했습니다");
  });

  return (
    <>
      <p className="text-body-small text-text-secondary">
        승인하면 예매자 전원에게 문자와 이메일이 가고, 그 표는 공제 없이 취소할 수 있습니다.
      </p>
      {reassignment.shortages.length > 0 && (
        <Banner tone="danger" title="신청한 뒤에 표가 팔려 새 배치도에 자리가 모자랍니다">
          승인할 수 없습니다. 반려하고 다시 신청받아 주세요.
        </Banner>
      )}
      {reason !== undefined && (
        <TextArea
          label="반려 사유"
          helper="주최자에게 그대로 보냅니다"
          autoFocus
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          error={reject.fieldErrors.reason}
        />
      )}
      <FormError error={approve.formError ?? reject.formError} />
      <div className="flex justify-end gap-xs">
        {reason === undefined ? (
          <>
            <Button variant="secondary" size="medium" disabled={approve.pending} onClick={() => setReason("")}>
              반려
            </Button>
            <Button size="medium" pending={approve.pending} disabled={reassignment.shortages.length > 0} onClick={() => setConfirming(true)}>
              승인
            </Button>
          </>
        ) : (
          <>
            <Button variant="secondary" size="medium" disabled={reject.pending} onClick={() => setReason(undefined)}>
              돌아가기
            </Button>
            <Button size="medium" pending={reject.pending} disabled={reason.trim() === ""} onClick={() => reject.submit(reason.trim())}>
              반려하기
            </Button>
          </>
        )}
      </div>
      <Dialog
        open={confirming}
        title={`${NAMES[kind]} 신청을 승인할까요?`}
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              돌아가기
            </Button>
            <Button size="medium" onClick={() => approve.submit()}>
              승인하기
            </Button>
          </>
        }
      >
        예매 {formatNumber(bookingTickets)}장의 예매자에게 바로 알립니다.{newFloorPlan && " 좌석도 새 배치도로 옮겨집니다."} 되돌릴 수 없습니다.
      </Dialog>
    </>
  );
}
