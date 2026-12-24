"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import {
  exemptCompensation,
  forceMajeureKey,
  getForceMajeureReview,
  payCompensation,
  WORK_QUEUE_KEY,
  type ForceMajeureReview as Review,
} from "./adminReviewApi";
import { WORK_QUEUE_PAGE } from "./workKinds";

/** 불가항력 확인 — 보류한 배상을 면제할지 지급할지 정한다 (docs/04 "불가항력이면 배상이 없습니다") */
export function ForceMajeureReview({ cancellationId }: { cancellationId: number }) {
  const review = useQuery({ queryKey: forceMajeureKey(cancellationId), queryFn: () => getForceMajeureReview(cancellationId) });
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
                {" / 불가항력 확인"}
              </nav>
            }
            title="불가항력 확인"
            description={`${data.organizerName} · ${data.eventTitle} · ${cancelledOf(data)}`}
          />
          <div className="flex max-w-[640px] flex-col gap-md">
            {data.decision !== "AWAITING" && (
              <Banner
                tone={data.decision === "PAID" ? "success" : "neutral"}
                title={data.decision === "PAID" ? "배상을 지급한 건입니다" : "배상을 면제한 건입니다"}
              >
                {data.decidedAt && `${formatMonthDayWeekday(data.decidedAt)} ${formatTime(data.decidedAt)} 처리`}
              </Banner>
            )}
            <Card>
              <dl className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md">
                <SummaryRow label="예매자">{formatNumber(data.bookers)}명</SummaryRow>
                <SummaryRow label="환불">
                  {formatWon(data.refundAmount)} {data.refundsOpen ? "처리 중" : "완료"}
                </SummaryRow>
                <SummaryRow label={data.decision === "AWAITING" ? "보류 중인 배상" : "배상 (10%)"}>{formatWon(data.heldAmount)}</SummaryRow>
              </dl>
              <p className="text-body-medium whitespace-pre-wrap text-text-primary">사유: {data.explanation}</p>
              {data.decision === "AWAITING" && <Decision review={data} />}
            </Card>
          </div>
        </>
      )}
    </QueryView>
  );
}

/** "8/29 (토) 19:30 회차 취소". 여러 회차면 "8/28 (금) 외 2회차 행사 취소" */
function cancelledOf({ sessions, reason }: Review): string {
  const [first, ...others] = sessions;
  const when = [formatMonthDayWeekday(first.date), others.length === 0 ? first.startTime : `외 ${others.length}회차`].filter(Boolean).join(" ");
  return `${when} ${reason}`;
}

function Decision({ review: { cancellationId, bookers, heldAmount } }: { review: Review }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [choosing, setChoosing] = useState<"exempt" | "pay">();
  const decision = useSubmit(async (pays: boolean) => {
    setChoosing(undefined);
    await (pays ? payCompensation(cancellationId) : exemptCompensation(cancellationId));
    await queryClient.invalidateQueries({ queryKey: WORK_QUEUE_KEY });
    queryClient.removeQueries({ queryKey: forceMajeureKey(cancellationId) });
    showToast(pays ? "배상을 지급했습니다" : "배상을 면제했습니다", "success");
    router.push(WORK_QUEUE_PAGE);
  });
  const pays = choosing === "pay";

  return (
    <>
      <p className="text-body-small text-text-secondary">결과는 예매자와 주최자에게 이메일로 갑니다.</p>
      <FormError error={decision.formError} />
      <div className="flex justify-end gap-xs">
        <Button variant="secondary" size="medium" disabled={decision.pending} onClick={() => setChoosing("pay")}>
          배상 지급
        </Button>
        <Button size="medium" pending={decision.pending} onClick={() => setChoosing("exempt")}>
          배상 면제
        </Button>
      </div>
      <Dialog
        open={choosing !== undefined}
        title={pays ? "배상을 지급하시겠습니까?" : "배상을 면제하시겠습니까?"}
        onClose={() => setChoosing(undefined)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setChoosing(undefined)}>
              돌아가기
            </Button>
            <Button size="medium" onClick={() => decision.submit(pays)}>
              {pays ? "지급하기" : "면제하기"}
            </Button>
          </>
        }
      >
        {pays
          ? `예매자 ${formatNumber(bookers)}명에게 ${formatWon(heldAmount)}을 배상합니다. 주최자의 정산에서 뺍니다.`
          : `불가항력으로 인정합니다. 예매자 ${formatNumber(bookers)}명에게 ${formatWon(heldAmount)}을 배상하지 않습니다.`}{" "}
        되돌릴 수 없습니다.
      </Dialog>
    </>
  );
}
