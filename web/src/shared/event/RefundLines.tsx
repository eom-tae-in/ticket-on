import type { components } from "@/shared/api/schema";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { SummaryRow } from "@/shared/ui/SummaryRow";

type RefundLine = components["schemas"]["RefundLineResponse"];

/** R석 52장 × 40,000원 — 2,080,000원 */
export function RefundLines({ lines }: { lines: readonly RefundLine[] }) {
  return lines.map(({ zoneName, count, unitAmount, total }) => (
    <SummaryRow key={`${zoneName}-${unitAmount}`} label={`${zoneName} ${formatNumber(count)}장 × ${formatWon(unitAmount)}`}>
      {formatWon(total)}
    </SummaryRow>
  ));
}
