"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TotalRow } from "@/shared/layout/TotalRow";
import { formatFullDate, formatMonthDayWeekday, koreanToday } from "@/shared/lib/koreanTime";
import { formatDeduction, formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextField } from "@/shared/ui/TextField";
import { confirmReceivablePayment, getReceivableReview, receivableKey, type ReceivableReview as Review } from "./adminReviewApi";
import { Outcome, TaskFrame } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";
import { WORK_QUEUE_PAGE } from "./workKinds";

/** 미수금 납부 확인 — 주최자가 보낸 돈을 관리자가 통장에서 확인한다 */
export function ReceivableReview({ receivableId }: { receivableId: number }) {
  const review = useQuery({ queryKey: receivableKey(receivableId), queryFn: () => getReceivableReview(receivableId) });
  return (
    <QueryView query={review}>
      {(data) => (
        <TaskFrame name="미수금 납부 확인" description={data.organizerName}>
          {data.status === "PAID" && <Outcome done title={`${data.paidOn ? formatFullDate(data.paidOn) : ""}에 받은 미수금입니다`} />}
          {data.status === "DEDUCTED" && <Outcome done title="다음 정산에서 뺀 미수금입니다" />}
          <Card>
            <Amounts review={data} />
            {data.status === "OPEN" && <Confirmation review={data} />}
          </Card>
        </TaskFrame>
      )}
    </QueryView>
  );
}

function Amounts({ review: { eventTitle, eventEndedOn, eventCancelled, amounts, amount } }: { review: Review }) {
  return (
    <FactBox>
      <SummaryRow label="미수금이 생긴 행사" wrap>
        {eventTitle} · {formatMonthDayWeekday(eventEndedOn)} {eventCancelled ? "행사 취소" : "종료"}
      </SummaryRow>
      <SummaryRow label="순매출">{formatWon(amounts.netSales)}</SummaryRow>
      <SummaryRow label="배상">{formatDeduction(amounts.compensation)}</SummaryRow>
      {amounts.delayRefund > 0 && <SummaryRow label="지연 환급">{formatDeduction(amounts.delayRefund)}</SummaryRow>}
      <SummaryRow label="수수료">{formatDeduction(amounts.fee)}</SummaryRow>
      {amounts.previousReceivable > 0 && <SummaryRow label="이전 미수금">{formatDeduction(amounts.previousReceivable)}</SummaryRow>}
      <TotalRow label="받을 미수금">{formatWon(amount)}</TotalRow>
    </FactBox>
  );
}

function Confirmation({ review: { receivableId, organizerName, amount, arisenOn } }: { review: Review }) {
  const finish = useFinishTask(receivableKey(receivableId));
  const today = koreanToday();
  const [paidOn, setPaidOn] = useState(today);
  const [confirmed, setConfirmed] = useState(false);
  const { submit, pending, fieldErrors, formError } = useSubmit(
    async () => {
      await confirmReceivablePayment(receivableId, paidOn);
      await finish(`${organizerName}의 미수금 ${formatWon(amount)} 납부를 확인했습니다`);
    },
    { fieldOfCode: { RECEIVABLE_PAID_ON_OUT_OF_RANGE: "paidOn" } },
  );

  return (
    <>
      <TextField
        size="medium"
        type="date"
        label="입금일"
        min={arisenOn}
        max={today}
        value={paidOn}
        onChange={(event) => setPaidOn(event.target.value)}
        error={fieldErrors.paidOn}
      />
      <CheckboxField
        label="입금자와 금액이 맞는지 확인했습니다"
        checked={confirmed}
        onChange={(event) => setConfirmed(event.target.checked)}
      />
      <FormError error={formError} />
      <div className="flex justify-end gap-xs">
        <ButtonLink href={WORK_QUEUE_PAGE} variant="secondary" size="medium">
          취소
        </ButtonLink>
        <Button size="medium" pending={pending} disabled={!confirmed || paidOn === ""} onClick={() => submit()}>
          납부 확인
        </Button>
      </div>
    </>
  );
}
