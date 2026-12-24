"use client";

import { Pencil, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { koreanToday } from "@/shared/lib/koreanTime";
import { formatDiscount, formatNumber } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { Badge } from "@/shared/ui/Badge";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { IconButton } from "@/shared/ui/IconButton";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import { DiscountFields, discountOf, PeriodFields, periodOf } from "./DiscountFields";
import { addEarlyBird, changeEarlyBird, removeEarlyBird, type EarlyBird, type EventPath, type NewEarlyBird, type Pricing } from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { amountOf, MoneyField } from "./MoneyField";
import { formatDiscountPeriod, toDiscountPeriod } from "./prices";
import { SectionNote, StepSection } from "./SetupFrame";

type EarlyBirdSectionProps = { path: EventPath; pricing: Pricing; onSaved: () => Promise<unknown> };

/** 조기예매 — 만든 순서대로 1차, 2차라고 부른다 */
export function EarlyBirdSection({ path, pricing, onSaved }: EarlyBirdSectionProps) {
  const [editing, setEditing] = useState<EarlyBird | "new">();
  const { earlyBirds, zones } = pricing;
  const remove = useAction(async ({ earlyBirdId }: EarlyBird) => {
    await removeEarlyBird({ ...path, earlyBirdId });
    await onSaved();
  });
  const nameOf = (earlyBirdId: number) => `${earlyBirds.findIndex((each) => each.earlyBirdId === earlyBirdId) + 1}차 얼리버드`;

  async function save(body: NewEarlyBird) {
    if (editing === "new") {
      await addEarlyBird(path, body);
    } else if (editing) {
      await changeEarlyBird({ ...path, earlyBirdId: editing.earlyBirdId }, body);
    }
    await onSaved();
  }

  return (
    <StepSection title="조기예매">
      {earlyBirds.length > 0 && (
        <ul className="flex flex-col gap-sm">
          {earlyBirds.map((earlyBird) => {
            const { earlyBirdId, discount, quantity, period, overlappingEarlyBirdIds } = earlyBird;
            const name = nameOf(earlyBirdId);
            return (
              <li key={earlyBirdId} className="flex flex-col gap-sm rounded-lg border border-border-default p-md">
                <div className="flex items-start gap-sm">
                  <div className="flex min-w-0 flex-1 flex-wrap items-center gap-xs">
                    <h4 className="text-heading-small text-text-primary">
                      {[name, formatDiscount(discount), quantity && `${formatNumber(quantity)}장`, formatDiscountPeriod(period)]
                        .filter(Boolean)
                        .join(" · ")}
                    </h4>
                    <Badge>{describeScope(earlyBird, pricing)}</Badge>
                  </div>
                  <div className="-my-xs flex">
                    <IconButton
                      label={`${name} 고치기`}
                      icon={<Pencil aria-hidden className="size-icon-md" />}
                      onClick={() => setEditing(earlyBird)}
                    />
                    <IconButton
                      label={`${name} 지우기`}
                      icon={<Trash2 aria-hidden className="size-icon-md" />}
                      onClick={() => remove.run(earlyBird)}
                    />
                  </div>
                </div>
                <p className="text-body-small text-text-secondary">
                  {quantity ? "수량이 다 팔리거나 기간이 끝나면" : "기간이 끝나면"} 마감되고, 취소돼도 다시 열리지 않습니다. 관객에게는 남은 수 대신
                  “얼마 남지 않음 / 마감 임박”으로 보입니다.
                </p>
                {overlappingEarlyBirdIds.length > 0 && (
                  <Banner tone="warning" title={`${overlappingEarlyBirdIds.map(nameOf).join(", ")}와 기간이 겹칩니다`}>
                    일부러 겹친 것이 아니면 기간을 고쳐 주세요.
                  </Banner>
                )}
              </li>
            );
          })}
        </ul>
      )}
      {zones.length === 0 ? (
        <SectionNote>구역을 먼저 만들어 주세요.</SectionNote>
      ) : (
        <div>
          <Button
            variant="secondary"
            size="medium"
            leadingIcon={<Plus aria-hidden className="size-icon-md" />}
            onClick={() => setEditing("new")}
          >
            조기예매 만들기
          </Button>
        </div>
      )}
      {editing && (
        <EarlyBirdDialog
          pricing={pricing}
          earlyBird={editing === "new" ? undefined : editing}
          onSave={save}
          onClose={() => setEditing(undefined)}
        />
      )}
    </StepSection>
  );
}

/** 할인이 닿는 구역과 상품. 끈 것이 없으면 "모든 구역" */
function describeScope({ excludedZoneIds, excludedBundleProductIds, singleSessionExcluded }: EarlyBird, { zones, bundleProducts }: Pricing): string {
  const zoneNames = zones.filter(({ zoneId }) => !excludedZoneIds.includes(zoneId)).map(({ name }) => name);
  const productNames = [
    ...(singleSessionExcluded ? [] : ["1일권"]),
    ...bundleProducts.filter(({ bundleProductId }) => !excludedBundleProductIds.includes(bundleProductId)).map(({ name }) => name),
  ];
  const allProducts = productNames.length === bundleProducts.length + 1;
  return [zoneNames.length === zones.length ? "모든 구역" : zoneNames.join(" · "), !allProducts && `${productNames.join(" · ")}만`]
    .filter(Boolean)
    .join(" / ");
}

type EarlyBirdDialogProps = {
  pricing: Pricing;
  earlyBird?: EarlyBird;
  onSave: (body: NewEarlyBird) => Promise<void>;
  onClose: () => void;
};

function EarlyBirdDialog({ pricing: { zones, bundleProducts }, earlyBird, onSave, onClose }: EarlyBirdDialogProps) {
  const [zoneIds, setZoneIds] = useState<ReadonlySet<number>>(
    () => new Set(zones.map(({ zoneId }) => zoneId).filter((zoneId) => !earlyBird?.excludedZoneIds.includes(zoneId))),
  );
  const [bundleIds, setBundleIds] = useState<ReadonlySet<number>>(
    () => new Set(bundleProducts.map(({ bundleProductId }) => bundleProductId).filter((id) => !earlyBird?.excludedBundleProductIds.includes(id))),
  );
  const [singleSession, setSingleSession] = useState(!earlyBird?.singleSessionExcluded);
  const [today] = useState(() => koreanToday());

  return (
    <FormDialog
      title={earlyBird ? "조기예매 고치기" : "조기예매 만들기"}
      submitLabel={earlyBird ? "고치기" : "만들기"}
      onSubmit={(values) =>
        onSave({
          discount: discountOf(values),
          period: periodOf(values),
          quantity: amountOf(textOf(values, "quantity")) ?? null,
          singleSessionExcluded: !singleSession,
          excludedZoneIds: zones.map(({ zoneId }) => zoneId).filter((zoneId) => !zoneIds.has(zoneId)),
          excludedBundleProductIds: bundleProducts.map(({ bundleProductId }) => bundleProductId).filter((id) => !bundleIds.has(id)),
        })
      }
      onClose={onClose}
      fieldOfCode={{
        DISCOUNT_MAKES_PRICE_ZERO: "discount.value",
        EARLY_BIRD_SCOPE_EMPTY: "excludedZoneIds",
        EARLY_BIRD_QUANTITY_BELOW_CLAIMED: "quantity",
      }}
    >
      {(fieldErrors) => (
        <>
          <DiscountFields discount={earlyBird?.discount} fieldErrors={fieldErrors} />
          <MoneyField
            label="수량 (선택)"
            name="quantity"
            helper="먼저 고른 이만큼만 할인합니다. 비우면 기간 동안 모두 할인합니다"
            defaultAmount={earlyBird?.quantity}
            error={fieldErrors.quantity}
          />
          <PeriodFields period={earlyBird?.period ?? toDiscountPeriod(today, today)} serverName="period" fieldErrors={fieldErrors} />
          <CheckboxGroup
            label="할인할 구역"
            options={zones.map(({ zoneId, name }) => ({ id: zoneId, label: name }))}
            selected={zoneIds}
            onChange={setZoneIds}
            error={fieldErrors.excludedZoneIds}
          />
          {bundleProducts.length > 0 && (
            <div>
              <CheckboxGroup
                label="할인할 묶음권"
                options={bundleProducts.map(({ bundleProductId, name }) => ({ id: bundleProductId, label: name }))}
                selected={bundleIds}
                onChange={setBundleIds}
              />
              <CheckboxField
                label="1일권도 할인"
                description="회차 하나짜리 표입니다. 끄면 묶음권만 할인합니다"
                checked={singleSession}
                onChange={() => setSingleSession(!singleSession)}
              />
            </div>
          )}
        </>
      )}
    </FormDialog>
  );
}
