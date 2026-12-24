import { formatDotPeriod } from "@/shared/lib/koreanTime";
import { formatWon, formatWonRange } from "@/shared/lib/money";
import { Badge } from "@/shared/ui/Badge";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import { PageSection } from "@/shared/layout/PageSection";
import type { PublicEvent } from "@/shared/event/loadEvent";

const URGENCIES = {
  NONE: undefined,
  RUNNING_LOW: "얼마 남지 않음",
  ALMOST_GONE: "마감 임박",
} as const;

/** 구역마다의 가격과 조기예매, 묶음권 */
export function EventPrices({ event }: { event: PublicEvent }) {
  return (
    <PageSection title="가격" caption={`1회 최대 ${event.maxSeatsPerSelection}매`}>
      <ul className="flex flex-wrap gap-x-xl gap-y-sm">
        {event.zones.map((zone) => {
          const urgency = zone.earlyBirdUrgency && URGENCIES[zone.earlyBirdUrgency];
          return (
            <li key={zone.zoneId} className="flex flex-col gap-2xs">
              <ZoneLegendItem color={zone.color} name={zone.name}>
                {formatWonRange(zone.lowestPrice, zone.highestPrice)}
              </ZoneLegendItem>
              {zone.earlyBirdPrice != null && (
                <span className="flex flex-wrap items-center gap-xs text-body-small text-text-brand">
                  조기예매 {formatWon(zone.earlyBirdPrice)}
                  {zone.lowestPrice !== zone.highestPrice && "부터"}
                  {urgency && <Badge tone="warning">{urgency}</Badge>}
                </span>
              )}
            </li>
          );
        })}
      </ul>
      {event.bundles.length > 0 && (
        <ul className="flex flex-col gap-xs border-t border-border-subtle pt-sm">
          {event.bundles.map((bundle) => (
            <li key={bundle.bundleProductId} className="flex items-start justify-between gap-md">
              <span className="min-w-0">
                <span className="block text-label-medium text-text-primary">{bundle.name}</span>
                <span className="block text-caption text-text-secondary">
                  {formatDotPeriod(bundle.dates[0], bundle.dates[bundle.dates.length - 1])} · {bundle.discountRate}% 할인
                </span>
              </span>
              <span className="shrink-0 text-body-medium text-text-secondary">
                {bundle.startingPrice == null ? "매진" : `${formatWon(bundle.startingPrice)}부터`}
              </span>
            </li>
          ))}
        </ul>
      )}
      <p className="text-body-small text-text-secondary">
        조기예매 할인은 결제할 때 자동으로 적용되고, 쿠폰은 결제 화면에서 넣을 수 있습니다.
      </p>
    </PageSection>
  );
}
