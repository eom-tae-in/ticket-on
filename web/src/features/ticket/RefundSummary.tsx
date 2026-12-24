import { formatWon } from "@/shared/lib/money";
import { deductionBasisOf, type TicketRefund } from "@/shared/ticket/refundBasis";
import { SummaryRow } from "@/shared/ui/SummaryRow";

/** 돌려받을 돈 — 환불과 배상 */
export function returnAmountOf(refunds: readonly TicketRefund[]): number {
  return sumOf(refunds, (refund) => refund.refundAmount + refund.compensation);
}

type RefundSummaryProps = {
  /** 하나 이상 */
  refunds: readonly TicketRefund[];
  /** 환불 예정 아래의 작은 글 */
  note?: string;
};

/** 결제한 돈에서 환불 예정까지의 계산을 그대로 보인다 */
export function RefundSummary({ refunds, note }: RefundSummaryProps) {
  const alreadyRefunded = sumOf(refunds, (refund) => refund.alreadyRefundedAmount);
  const compensation = sumOf(refunds, (refund) => refund.compensation);
  // 관람일이나 면제가 다른 티켓을 함께 골랐으면 공제를 나눠 적는다
  const deductions = new Map<string, number>();
  for (const refund of refunds) {
    const basis = deductionBasisOf(refund);
    deductions.set(basis, (deductions.get(basis) ?? 0) + refund.deduction);
  }

  return (
    <dl className="flex flex-col gap-xs rounded-lg bg-bg-subtle p-md">
      <SummaryRow label="결제 금액">{formatWon(sumOf(refunds, (refund) => refund.paidAmount))}</SummaryRow>
      {alreadyRefunded > 0 && <SummaryRow label="이미 환불한 금액">−{formatWon(alreadyRefunded)}</SummaryRow>}
      {[...deductions].map(([basis, deduction]) => (
        <SummaryRow key={basis} label={`취소 공제 (${basis})`}>
          {deduction > 0 && "−"}
          {formatWon(deduction)}
        </SummaryRow>
      ))}
      {compensation > 0 && <SummaryRow label="배상 (10%)">+{formatWon(compensation)}</SummaryRow>}
      <div className="flex items-center justify-between border-t border-border-default pt-sm">
        <dt className="text-heading-small text-text-primary">환불 예정</dt>
        <dd className="text-end">
          <p className="text-heading-medium text-text-primary">{formatWon(returnAmountOf(refunds))}</p>
          {note && <p className="text-caption text-text-secondary">{note}</p>}
        </dd>
      </div>
    </dl>
  );
}

function sumOf(refunds: readonly TicketRefund[], amountOf: (refund: TicketRefund) => number): number {
  return refunds.reduce((sum, refund) => sum + amountOf(refund), 0);
}
