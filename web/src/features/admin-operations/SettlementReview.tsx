"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { Breadcrumb } from "@/shared/layout/Breadcrumb";
import { Card } from "@/shared/layout/Card";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { TotalRow } from "@/shared/layout/TotalRow";
import { formatFullDate, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatBalance, formatDeduction, formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { SETTLEMENTS } from "@/shared/navigation/adminPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { PageHeader } from "@/shared/ui/PageHeader";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import { completeSettlement, getSettlementReview, SETTLEMENTS_KEY, type SettlementReview as Review } from "./operationsApi";

/** 정산 완료 — 계좌로 보낸 뒤 표시한다. 마이너스면 보내지 않고 미수금으로 남긴다 (docs/09) */
export function SettlementReview({ eventId }: { eventId: number }) {
  const review = useQuery({
    queryKey: [...SETTLEMENTS_KEY, eventId],
    queryFn: () => getSettlementReview(eventId),
    refetchOnMount: "always",
  });
  return (
    <QueryView query={review}>
      {(data) => (
        <>
          <PageHeader
            breadcrumb={<Breadcrumb parent={SETTLEMENTS} current={data.eventTitle} />}
            title={data.eventTitle}
            description={`${data.organizerName} · ${formatMonthDayWeekday(data.endedOn)} ${data.cancelled ? "행사 취소" : "종료"} · 기한 ${formatMonthDayWeekday(data.dueDate)}`}
          />
          <div className="flex max-w-[640px] flex-col gap-md">
            <StateNotice review={data} />
            <Card>
              <Amounts amounts={data.amounts} />
              <Account account={data.account} />
              {!data.completedAt && !data.held && !data.compensationUndecided && <Completion review={data} onOutdated={review.refetch} />}
            </Card>
          </div>
        </>
      )}
    </QueryView>
  );
}

function StateNotice({ review: { completedAt, held, compensationUndecided } }: { review: Review }) {
  if (completedAt) {
    return <Banner tone="success" title={`${formatFullDate(completedAt)}에 정산을 마쳤습니다`} />;
  }
  if (held) {
    return (
      <Banner tone="danger" title="영구 정지한 주최자의 정산입니다">
        정산 대기금을 보류합니다. 관객 피해를 정리할 때까지 보내지 않습니다.
      </Banner>
    );
  }
  return (
    compensationUndecided && (
      <Banner tone="warning" title="불가항력 확인이 끝나지 않았습니다">
        배상이 정해져야 정산액을 알 수 있습니다. 처리 목록에서 먼저 확인해 주세요.
      </Banner>
    )
  );
}

function Amounts({ amounts }: Pick<Review, "amounts">) {
  return (
    <FactBox>
      <SummaryRow label="판매액">{formatWon(amounts.sales)}</SummaryRow>
      <SummaryRow label="환불">{formatDeduction(amounts.refunds)}</SummaryRow>
      <SummaryRow label="순매출">{formatWon(amounts.netSales)}</SummaryRow>
      <SummaryRow label="배상">{formatDeduction(amounts.compensation)}</SummaryRow>
      <SummaryRow label="지연 환급">{formatDeduction(amounts.delayRefund)}</SummaryRow>
      <SummaryRow label="수수료">{formatDeduction(amounts.fee)}</SummaryRow>
      <SummaryRow label="이전 미수금">{formatDeduction(amounts.previousReceivable)}</SummaryRow>
      <TotalRow label="정산액">{formatBalance(amounts.balance)}</TotalRow>
    </FactBox>
  );
}

function Account({ account }: Pick<Review, "account">) {
  if (!account) {
    return <p className="text-body-medium text-text-secondary">등록한 정산 계좌가 없습니다.</p>;
  }
  return (
    <FactBox>
      <SummaryRow label="받는 계좌" wrap>
        {account.bankName} {account.accountNumber}
      </SummaryRow>
      <SummaryRow label="예금주" wrap>
        {account.accountHolder}
      </SummaryRow>
    </FactBox>
  );
}

type CompletionProps = { review: Review; onOutdated: () => Promise<unknown> };

function Completion({ review: { eventId, eventTitle, amounts, account }, onOutdated }: CompletionProps) {
  const { balance } = amounts;
  const router = useRouter();
  const queryClient = useQueryClient();
  const showToast = useToast();
  const [confirmed, setConfirmed] = useState(false);
  const { submit, pending, formError } = useSubmit(async (accountNumber: string) => {
    try {
      await completeSettlement(eventId, { balance, accountNumber });
    } catch (error) {
      if (error instanceof ApiError && error.status === 409) {
        // 그사이 금액이나 계좌가 바뀌었다. 바뀐 것을 보이고 다시 확인받는다
        setConfirmed(false);
        await onOutdated();
      }
      throw error;
    }
    await queryClient.invalidateQueries({ queryKey: SETTLEMENTS_KEY });
    showToast(`${eventTitle} 정산을 마쳤습니다`, "success");
    router.push(SETTLEMENTS.href);
  });
  if (!account) {
    return null;
  }
  const confirmation =
    balance > 0
      ? `위 계좌로 ${formatWon(balance)}을 보냈습니다`
      : balance === 0
        ? "보낼 돈이 없는 것을 확인했습니다"
        : `보내지 않고 ${formatWon(-balance)}을 미수금으로 남깁니다`;

  return (
    <>
      <CheckboxField label={confirmation} checked={confirmed} onChange={(event) => setConfirmed(event.target.checked)} />
      <FormError error={formError} />
      <div className="flex justify-end gap-xs">
        <ButtonLink href={SETTLEMENTS.href} variant="secondary" size="medium">
          닫기
        </ButtonLink>
        <Button size="medium" pending={pending} disabled={!confirmed} onClick={() => submit(account.accountNumber)}>
          정산 완료
        </Button>
      </div>
    </>
  );
}
