import { SummaryRow } from "@/shared/ui/SummaryRow";
import { PageSection } from "@/shared/layout/PageSection";
import { cancellationPeriods } from "./cancellationPeriods";
import type { PublicEvent } from "@/shared/event/loadEvent";

/** 취소하면 언제 얼마를 떼는지 */
export function CancellationRules({ event }: { event: PublicEvent }) {
  return (
    <PageSection title="취소·환불 규정" caption="소비자분쟁해결기준">
      <dl className="flex flex-col gap-xs">
        {cancellationPeriods(event.cancellationFeeTiers).map(({ period, deductionRate }) => (
          <SummaryRow key={period} label={period}>
            {deductionRate === 0 ? "공제 없음" : `${deductionRate}%`}
          </SummaryRow>
        ))}
      </dl>
      <div className="flex flex-col gap-2xs text-body-small text-text-secondary">
        <p>
          예매 후 24시간 안에 취소하면 공제 없이 전액 환불합니다(관람일 3일 전까지). 주최자 사정으로 내용이 바뀌면 공제가 면제됩니다.
        </p>
        {event.minimumAge > 0 && <p>만 {event.minimumAge}세 이상 관람가입니다. 연령 미달 시 입장이 거부되며 환불되지 않습니다.</p>}
      </div>
    </PageSection>
  );
}
