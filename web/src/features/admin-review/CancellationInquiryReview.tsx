"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TwoColumns } from "@/shared/layout/TwoColumns";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { CancellationChoiceRow } from "@/shared/ticket/CancellationChoiceRow";
import { RefundSummary } from "@/shared/ticket/RefundSummary";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { useCancellationChoices } from "@/shared/ticket/useCancellationChoices";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextArea } from "@/shared/ui/TextArea";
import {
  cancellationInquiryKey,
  cancelOnBehalf,
  getCancellationInquiry,
  rejectCancellationInquiry,
  type CancellationInquiry,
} from "./adminReviewApi";
import { formatMoment, Outcome } from "./TaskFrame";
import { useFinishTask } from "./useFinishTask";
import { WORK_QUEUE } from "./workKinds";

/** 취소 문의 — 관객이 취소하려던 때 오류가 있었으면 그때를 기준으로 대신 취소한다 (docs/08) */
export function CancellationInquiryReview({ inquiryId }: { inquiryId: number }) {
  const inquiry = useQuery({ queryKey: cancellationInquiryKey(inquiryId), queryFn: () => getCancellationInquiry(inquiryId) });
  return (
    <QueryView query={inquiry}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={<Breadcrumb parent={WORK_QUEUE} current="취소 문의" />}
            title="취소 문의"
            description={`예매 ${data.booking.bookingNumber} · ${data.booking.eventTitle}`}
          />
          <TwoColumns
            main={<Booking inquiry={data} />}
            side={
              data.status === "WAITING" ? (
                <Decision inquiry={data} onOutdated={inquiry.refetch} />
              ) : (
                <Outcome
                  done={data.status === "CANCELLED"}
                  title={data.status === "CANCELLED" ? "대신 취소한 문의입니다" : "거절한 문의입니다"}
                  at={data.closedAt}
                  reason={data.rejectionReason}
                />
              )
            }
          />
        </>
      )}
    </QueryView>
  );
}

function Booking({ inquiry: { booking, inquiredAt, errorDescription } }: { inquiry: CancellationInquiry }) {
  return (
    <Card title={`예매 ${booking.bookingNumber}`}>
      <FactBox>
        <SummaryRow label="예매자" wrap>
          {booking.audienceEmail ?? "탈퇴한 관객"}
        </SummaryRow>
        <SummaryRow label="예매한 때">{formatMoment(booking.bookedAt)}</SummaryRow>
        {booking.bundleName && <SummaryRow label="묶음권">{booking.bundleName}</SummaryRow>}
        {booking.tickets.map((ticket) => (
          <SummaryRow key={ticket.ticketId} label={`${ticket.label} · ${sessionsText(ticket.sessions)}`} wrap>
            {ticket.cancellationReason ? `취소됨 (${ticket.cancellationReason})` : formatWon(ticket.paidAmount)}
          </SummaryRow>
        ))}
        <SummaryRow label="결제한 금액">{formatWon(booking.paidAmount)}</SummaryRow>
      </FactBox>
      <Banner tone="info" title={`문의: ${formatMoment(inquiredAt)}`}>
        <span className="break-words whitespace-pre-wrap">{errorDescription}</span>
      </Banner>
    </Card>
  );
}

type DecisionProps = { inquiry: CancellationInquiry; onOutdated: () => Promise<unknown> };

function Decision({ inquiry: { inquiryId, inquiredAt, choices }, onOutdated }: DecisionProps) {
  const finish = useFinishTask(cancellationInquiryKey(inquiryId));
  const { countOf, setCount, chosen, returnAmount, requested } = useCancellationChoices(choices);
  const [confirmed, setConfirmed] = useState(false);
  /** 거절 사유. 거절을 누르기 전에는 없다 */
  const [reason, setReason] = useState<string>();
  const cancellation = useSubmit(async () => {
    try {
      await cancelOnBehalf(inquiryId, { choices: requested, expectedReturnAmount: returnAmount });
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        // 그사이 표나 금액이 바뀌었다. 바뀐 것을 보이고 다시 확인받는다
        await onOutdated();
      }
      throw error;
    }
    await finish(`${chosen.length}장을 대신 취소하고 ${formatWon(returnAmount)}을 환불했습니다`);
  });
  const rejection = useSubmit(async (written: string) => {
    await rejectCancellationInquiry(inquiryId, written);
    await finish("취소 문의를 거절했습니다");
  });

  if (reason !== undefined) {
    return (
      <Card title="문의 거절">
        <TextArea
          label="거절 사유"
          helper="기록에 남습니다. 관객에게는 문의에 답장해 알려 주세요"
          autoFocus
          value={reason}
          onChange={(event) => setReason(event.target.value)}
          error={rejection.fieldErrors.reason}
        />
        <FormError error={rejection.formError} />
        <div className="flex justify-end gap-xs">
          <Button variant="secondary" size="medium" disabled={rejection.pending} onClick={() => setReason(undefined)}>
            돌아가기
          </Button>
          <Button size="medium" pending={rejection.pending} disabled={reason.trim() === ""} onClick={() => rejection.submit(reason.trim())}>
            거절하기
          </Button>
        </div>
      </Card>
    );
  }
  return (
    <Card title="대신 취소">
      <p className="text-body-small text-text-secondary">관리자가 확인하는 것은 하나, 그 시각에 실제로 오류가 있었는지입니다.</p>
      <CheckboxField
        label={`${formatMoment(inquiredAt)} 무렵의 오류 기록을 확인했습니다`}
        checked={confirmed}
        onChange={(event) => setConfirmed(event.target.checked)}
      />
      <fieldset className="flex flex-col">
        <legend className="text-label-medium text-text-primary">취소할 표</legend>
        {choices.map((choice) => (
          <CancellationChoiceRow
            key={choice.ticketId}
            choice={choice}
            count={countOf(choice)}
            onChange={(count) => setCount(choice, count)}
          />
        ))}
      </fieldset>
      {chosen.length > 0 && <RefundSummary refunds={chosen} note={`${formatMoment(inquiredAt)} 기준`} />}
      <p className="text-caption text-text-secondary">
        공제는 지금이 아니라 문의한 때를 기준으로 계산합니다. 관객 사정에 따라 금액을 바꾸지 않습니다.
      </p>
      <FormError error={cancellation.formError} />
      <div className="flex flex-wrap justify-end gap-xs">
        <Button variant="secondary" size="medium" disabled={cancellation.pending} onClick={() => setReason("")}>
          거절
        </Button>
        <ConfirmedButton
          variant="danger"
          label={chosen.length === 0 ? "취소할 표를 골라 주세요" : `대신 취소 · ${formatWon(returnAmount)} 환불`}
          title={`${chosen.length}장을 대신 취소할까요?`}
          pending={cancellation.pending}
          disabled={chosen.length === 0 || !confirmed}
          onConfirm={() => cancellation.submit()}
        >
          {formatWon(returnAmount)}을 돌려줍니다. 좌석은 바로 풀려 되돌릴 수 없습니다.
        </ConfirmedButton>
      </div>
    </Card>
  );
}
