import type { BookingForm } from "./bookingForm";
import { withCurrent } from "./bookingOptions";
import { formatRate, rateAt, selectableRates, STANDARD_TIERS } from "./cancellationPolicy";

type Tiers = BookingForm["cancellationFeeTiers"];

/** 취소·환불 규정 — 구간마다 기준 이하의 공제율만 고른다 */
export function CancellationPolicyField({ tiers, onChange }: { tiers: Tiers; onChange: (tiers: Tiers) => void }) {
  return (
    <ul className="rounded-lg border border-border-default">
      {STANDARD_TIERS.map(({ fromDaysBefore, deductionRatePercent: standard, label }) => (
        <CancellationRow
          key={fromDaysBefore}
          label={label}
          standard={standard}
          rate={rateAt(tiers, fromDaysBefore)}
          onChange={(rate) =>
            onChange(
              STANDARD_TIERS.map((tier) => ({
                fromDaysBefore: tier.fromDaysBefore,
                deductionRatePercent: tier.fromDaysBefore === fromDaysBefore ? rate : rateAt(tiers, tier.fromDaysBefore),
              })),
            )
          }
        />
      ))}
    </ul>
  );
}

type CancellationRowProps = { label: string; standard: number; rate: number; onChange: (rate: number) => void };

function CancellationRow({ label, standard, rate, onChange }: CancellationRowProps) {
  return (
    <li className="flex min-h-[52px] flex-wrap items-center justify-between gap-md border-t border-border-subtle px-md py-xs text-body-medium first:border-t-0">
      <span className="text-text-primary">{label}</span>
      <span className="flex items-center gap-sm">
        {rate < standard && (
          <span className="text-caption text-text-success">
            기준 {formatRate(standard)}보다 {standard - rate}%p 적게 뗍니다
          </span>
        )}
        {standard === 0 ? (
          <span className="px-md text-text-secondary">{formatRate(0)}</span>
        ) : (
          <select
            aria-label={`${label} 공제율`}
            value={rate}
            onChange={(event) => onChange(Number(event.target.value))}
            className="h-control-sm rounded-md border border-border-strong bg-bg-surface px-sm text-body-medium text-text-primary focus:outline-2 focus:-outline-offset-2 focus:outline-border-focus"
          >
            {withCurrent(selectableRates(standard), rate).map((option) => (
              <option key={option} value={option}>
                {formatRate(option)}
              </option>
            ))}
          </select>
        )}
      </span>
    </li>
  );
}
