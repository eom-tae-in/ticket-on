"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { TextArea } from "@/shared/ui/TextArea";
import { useToast } from "@/shared/ui/Toast";
import { getQrReissueReview, qrReissueKey, rejectQrReissue, reissueQr, WORK_QUEUE_KEY, type QrReissueReview as Review } from "./adminReviewApi";
import { WORK_QUEUE_PAGE } from "./workKinds";

/** QR 재발행 — 관객이 신청한 티켓의 QR을 새로 바꾸거나 반려한다 (docs/07 "QR 재발행") */
export function QrReissueReview({ requestId }: { requestId: number }) {
  const review = useQuery({ queryKey: qrReissueKey(requestId), queryFn: () => getQrReissueReview(requestId) });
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
                {" / QR 재발행"}
              </nav>
            }
            title="QR 재발행"
            description={`예매 ${data.bookingNumber} · ${data.eventTitle} · ${formatMonthDayWeekday(data.requestedAt)} ${formatTime(data.requestedAt)} 신청`}
          />
          <div className="max-w-[640px]">{data.status === "REQUESTED" ? <Decision review={data} /> : <Decided review={data} />}</div>
        </>
      )}
    </QueryView>
  );
}

function sessionsOf({ sessions }: Review["tickets"][number]): string {
  return sessions.map(({ date, startTime }) => [formatMonthDayWeekday(date), startTime].filter(Boolean).join(" ")).join(", ");
}

function Decision({ review }: { review: Review }) {
  const { requestId, tickets } = review;
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [chosen, setChosen] = useState<readonly number[]>(tickets.filter((ticket) => !ticket.cancelled).map((ticket) => ticket.ticketId));
  /** 반려 사유. 반려를 누르기 전에는 없다 */
  const [reason, setReason] = useState<string>();

  async function finish(message: string) {
    await queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY });
    queryClient.removeQueries({ queryKey: qrReissueKey(requestId) });
    showToast(message, "success");
    router.push(WORK_QUEUE_PAGE);
  }
  const approve = useSubmit(async () => {
    await reissueQr(requestId, [...chosen]);
    await finish(`${chosen.length}장의 QR을 재발행했습니다`);
  });
  const reject = useSubmit(async (written: string) => {
    await rejectQrReissue(requestId, written);
    await finish("QR 재발행 신청을 반려했습니다");
  });

  return (
    <Card>
      <p className="text-body-medium whitespace-pre-wrap text-text-primary">사유: {review.reason}</p>
      <fieldset>
        <legend className="sr-only">재발행할 티켓</legend>
        {tickets.map((ticket) => (
          <CheckboxField
            key={ticket.ticketId}
            label={ticket.label}
            description={ticket.cancelled ? `${sessionsOf(ticket)} · 취소된 티켓이라 재발행할 수 없습니다` : sessionsOf(ticket)}
            disabled={ticket.cancelled}
            checked={chosen.includes(ticket.ticketId)}
            onChange={(event) =>
              setChosen(event.target.checked ? [...chosen, ticket.ticketId] : chosen.filter((id) => id !== ticket.ticketId))
            }
          />
        ))}
      </fieldset>
      <p className="text-body-small text-text-secondary">재발행하면 지금 QR과 공유 링크는 바로 무효가 됩니다.</p>
      {reason !== undefined && (
        <TextArea
          label="반려 사유"
          helper="신청한 분에게 그대로 보냅니다"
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
            <Button size="medium" pending={approve.pending} disabled={chosen.length === 0} onClick={() => approve.submit()}>
              {chosen.length > 0 ? `${chosen.length}장 재발행` : "재발행"}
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
    </Card>
  );
}

function Decided({ review }: { review: Review }) {
  const reissued = review.status === "REISSUED";
  return (
    <div className="flex flex-col gap-md">
      <Banner tone={reissued ? "success" : "neutral"} title={reissued ? "재발행한 신청입니다" : "반려한 신청입니다"}>
        {review.reviewedAt && (
          <p>
            {formatMonthDayWeekday(review.reviewedAt)} {formatTime(review.reviewedAt)} 처리
          </p>
        )}
        {review.rejectionReason && <p>사유: {review.rejectionReason}</p>}
      </Banner>
      <Card title="신청한 티켓">
        <p className="text-body-medium whitespace-pre-wrap text-text-primary">사유: {review.reason}</p>
        <ul className="flex flex-col gap-xs">
          {review.tickets.map((ticket) => (
            <li key={ticket.ticketId}>
              <p className="text-body-medium text-text-primary">{ticket.label}</p>
              <p className="text-caption text-text-secondary">
                {sessionsOf(ticket)}
                {ticket.reissued ? " · 재발행함" : ticket.cancelled ? " · 취소됨" : reissued ? " · 재발행하지 않음" : ""}
              </p>
            </li>
          ))}
        </ul>
      </Card>
    </div>
  );
}
