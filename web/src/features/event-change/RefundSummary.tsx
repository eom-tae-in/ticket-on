import { formatNumber, formatWon } from "@/shared/lib/money";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import type { CancellationImpact, Cause, RefundLine } from "./eventChangeApi";

/** R석 52장 × 40,000원 — 2,080,000원 */
export function RefundLines({ lines }: { lines: readonly RefundLine[] }) {
  return lines.map(({ zoneName, count, unitAmount, total }) => (
    <SummaryRow key={`${zoneName}-${unitAmount}`} label={`${zoneName} ${formatNumber(count)}장 × ${formatWon(unitAmount)}`}>
      {formatWon(total)}
    </SummaryRow>
  ));
}

type RefundSummaryProps = {
  impact: CancellationImpact;
  cause: Cause;
  /** 구역마다의 줄도 보인다 */
  detailed?: boolean;
};

/** 돌려줄 돈 — 환불과 배상, 합계. 불가항력이면 배상은 관리자가 정할 때까지 더하지 않는다 */
export function RefundSummary({ impact, cause, detailed = false }: RefundSummaryProps) {
  const held = cause === "FORCE_MAJEURE";
  return (
    <dl className="flex flex-col gap-2xs rounded-lg bg-bg-subtle p-md text-text-primary">
      {detailed ? <RefundLines lines={impact.refundLines} /> : <SummaryRow label="환불">{formatWon(impact.refundAmount)}</SummaryRow>}
      <SummaryRow label="배상 10%">{held ? "관리자 확인 뒤" : formatWon(impact.compensation)}</SummaryRow>
      <SummaryRow label="합계 (정산에서 뺌)">
        <strong>{formatWon(impact.refundAmount + (held ? 0 : impact.compensation))}</strong>
      </SummaryRow>
    </dl>
  );
}
