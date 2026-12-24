"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { QueryView } from "@/shared/layout/QueryView";
import { ButtonLink } from "@/shared/ui/Button";
import { FormError } from "@/shared/ui/FormError";
import { BundleSection } from "./BundleSection";
import { CouponSection } from "./CouponSection";
import { EarlyBirdSection } from "./EarlyBirdSection";
import type { StepProps } from "./EventSetup";
import { changeZone, eventKey, eventPartKey, getFloorPlan, getPricing, type FloorPlan, type Pricing } from "./eventSetupApi";
import { MoneyField } from "./MoneyField";
import { PriceAdjustmentSection } from "./PriceAdjustmentSection";
import { SectionNote, SetupFrame, StepSection, StepTitle } from "./SetupFrame";
import { setupPage } from "./setupSteps";
import { StaffReservationSection } from "./StaffReservationSection";
import { useAutoSave } from "./useAutoSave";

/** 4단계 가격·할인 */
export function PricingStep({ path, wizard }: StepProps) {
  const pricing = useQuery({ queryKey: eventPartKey(path, "pricing"), queryFn: () => getPricing(path) });
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });

  return (
    <QueryView query={floorPlan}>
      {({ zones }) => (
        <QueryView query={pricing}>{(data) => <PricingForm path={path} wizard={wizard} pricing={data} zones={zones} />}</QueryView>
      )}
    </QueryView>
  );
}

/** 구역 id → 적은 기본가. 비웠으면 0 */
type BasePrices = Readonly<Record<number, number>>;

type PricingFormProps = StepProps & {
  pricing: Pricing;
  /** 기본가를 저장할 때 이름과 색, 정원을 함께 보낸다 */
  zones: FloorPlan["zones"];
};

function PricingForm({ path, wizard, pricing, zones }: PricingFormProps) {
  const queryClient = useQueryClient();
  const reload = () => queryClient.invalidateQueries({ queryKey: eventKey(path) });
  const [basePrices, setBasePrices] = useState<BasePrices>(() =>
    Object.fromEntries(zones.map(({ zoneId, basePrice }) => [zoneId, basePrice])),
  );
  const { save, track, pending, fieldErrors, formError, clearFieldErrors } = useAutoSave(basePrices, saveBasePrices);

  async function saveBasePrices(prices: BasePrices) {
    try {
      for (const { zoneId, name, color, capacity, basePrice } of zones) {
        if (prices[zoneId] !== basePrice) {
          await changeZone({ ...path, zoneId }, { name, color, capacity, basePrice: prices[zoneId] }).catch((caught) => {
            throw caught instanceof ApiError ? ApiError.ofField(String(zoneId), caught.fieldErrors.basePrice ?? caught.message) : caught;
          });
        }
      }
    } finally {
      await reload();
    }
  }

  return (
    <SetupFrame
      organizerId={path.organizerId}
      wizard={wizard}
      step="PRICING"
      saving={pending}
      onLeave={async () => ((await save(basePrices)) ? path.eventId : undefined)}
      footnote="단계를 넘길 때마다 자동 저장됩니다"
    >
      <div className="flex flex-col gap-3xl">
        <StepTitle title="가격 · 할인">가격은 구역에 붙고, 회차에는 조정값만 둡니다. 할인은 조기예매·쿠폰 두 가지뿐입니다.</StepTitle>
        <FormError error={formError} />
        <StepSection title="구역 기본가">
          {zones.length > 0 ? (
            <div className="grid items-start gap-md md:grid-cols-2">
              {zones.map(({ zoneId, name }) => (
                <MoneyField
                  key={zoneId}
                  label={`${name} 기본가 (원)`}
                  helper=""
                  defaultAmount={basePrices[zoneId]}
                  error={fieldErrors[zoneId]}
                  onAmountChange={(amount) => {
                    const changed = { ...basePrices, [zoneId]: amount ?? 0 };
                    setBasePrices(changed);
                    track(changed);
                    clearFieldErrors(String(zoneId));
                  }}
                  onBlur={() => save(basePrices)}
                />
              ))}
            </div>
          ) : (
            <div className="flex flex-col items-start gap-sm">
              <SectionNote>가격은 구역에 붙습니다. 3단계에서 구역을 먼저 만들어 주세요.</SectionNote>
              <ButtonLink variant="secondary" size="medium" href={setupPage(path.organizerId, path.eventId, "SEATING")}>
                구역 만들러 가기
              </ButtonLink>
            </div>
          )}
        </StepSection>
        <PriceAdjustmentSection path={path} pricing={pricing} onSaved={reload} />
        <StaffReservationSection
          path={path}
          zones={zones}
          description="관객에게 팔지 않고 초대권으로만 쓸 자리입니다. 지정석은 3단계 배치도에서 좌석을 골라 뺍니다."
        />
        <EarlyBirdSection path={path} pricing={pricing} onSaved={reload} />
        <CouponSection path={path} pricing={pricing} onSaved={reload} />
        <BundleSection path={path} pricing={pricing} onSaved={reload} />
      </div>
    </SetupFrame>
  );
}
