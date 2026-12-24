import { PageSection } from "@/shared/layout/PageSection";
import type { PublicEvent } from "@/shared/event/loadEvent";

/** 판매자 정보 — 전자상거래법에 따라 예매하기 전에 보여야 한다(docs/01 "통신판매중개자 의무") */
export function SellerInformation({ event: { business, organizerName } }: { event: PublicEvent }) {
  const rows = business
    ? [
        ["상호", business.tradeName],
        ["대표자", business.representativeName],
        ["사업장 주소", business.address],
        ["전화번호", business.phoneNumber],
        ["사업자등록번호", business.registrationNumber],
      ]
    : [["주최자", organizerName]];

  return (
    <PageSection title="판매자 정보">
      <dl className="flex flex-col gap-xs text-body-small">
        {rows.map(([label, value]) => (
          <div key={label} className="flex gap-sm">
            <dt className="w-[96px] shrink-0 text-text-secondary">{label}</dt>
            <dd className="min-w-0 text-text-primary">{value}</dd>
          </div>
        ))}
      </dl>
      {!business && (
        <p className="text-body-small text-text-secondary">
          비사업자 주최자입니다. 분쟁이 생기면 분쟁조정기구·법원의 요청이나 주최자 동의를 받아 연락처를 제공합니다.
        </p>
      )}
    </PageSection>
  );
}
