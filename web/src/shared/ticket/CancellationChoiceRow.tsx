import { formatWon } from "@/shared/lib/money";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { QuantityStepper } from "@/shared/ui/QuantityStepper";
import { sessionsText } from "./ticketSessions";
import type { CancellationChoice } from "./useCancellationChoices";

type CancellationChoiceRowProps = { choice: CancellationChoice; count: number; onChange: (count: number) => void };

/** 취소할 표 한 줄 — 좌석은 고르고, 스탠딩은 장수를 센다 */
export function CancellationChoiceRow({
  choice: { label, byQuantity, sessions, tickets, refusalMessage },
  count,
  onChange,
}: CancellationChoiceRowProps) {
  const when = sessionsText(sessions);
  const refused = tickets.length === 0;
  if (!byQuantity || refused) {
    return (
      <CheckboxField
        label={refused ? label : `${label} · ${formatWon(tickets[0].paidAmount)}`}
        description={refusalMessage ? `${when} · ${refusalMessage}` : when}
        disabled={refused}
        checked={count > 0}
        onChange={(event) => onChange(event.target.checked ? 1 : 0)}
      />
    );
  }
  const prices = tickets.map((ticket) => ticket.paidAmount);
  const samePrice = prices.every((price) => price === prices[0]);
  return (
    <div className="flex flex-col gap-2xs py-sm">
      <div className="flex items-center justify-between gap-md">
        <div className="min-w-0">
          <p className="text-body-medium text-text-primary">{samePrice ? `${label} · ${formatWon(prices[0])}` : label}</p>
          <p className="text-caption text-text-secondary">
            {when} · {tickets.length}장 예매
          </p>
        </div>
        <QuantityStepper label={`${label} 취소할 매수`} value={count} max={tickets.length} onChange={onChange} />
      </div>
      {!samePrice && <p className="text-caption text-text-secondary">금액이 높은 티켓부터 취소됩니다.</p>}
      {refusalMessage && <p className="text-caption text-text-secondary">나머지 티켓: {refusalMessage}</p>}
    </div>
  );
}
