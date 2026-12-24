"use client";

import { Pencil, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { formatMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { IconButton } from "@/shared/ui/IconButton";
import { TextField } from "@/shared/ui/TextField";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import {
  addBundleProduct,
  changeBundleProduct,
  removeBundleProduct,
  type BundleProduct,
  type EventPath,
  type NewBundleProduct,
  type Pricing,
} from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { amountOf, MoneyField } from "./MoneyField";
import { cheapestBundle, datesOf, defaultBundleRate } from "./prices";
import { SectionNote, StepSection } from "./SetupFrame";

type BundleSectionProps = { path: EventPath; pricing: Pricing; onSaved: () => Promise<unknown> };

/** 묶음권 — 수량형 구역에서만 판다 */
export function BundleSection({ path, pricing, onSaved }: BundleSectionProps) {
  const [editing, setEditing] = useState<BundleProduct | "new">();
  const { bundleProducts, sessions, zones } = pricing;
  const dates = datesOf(sessions);
  const quantityZones = zones.filter(({ kind }) => kind === "QUANTITY");
  const unavailable = unavailableReason(zones.length > 0, quantityZones.length > 0, dates.length);
  const remove = useAction(async ({ bundleProductId }: BundleProduct) => {
    await removeBundleProduct({ ...path, bundleProductId });
    await onSaved();
  });

  async function save(body: NewBundleProduct) {
    if (editing === "new") {
      await addBundleProduct(path, body);
    } else if (editing) {
      await changeBundleProduct({ ...path, bundleProductId: editing.bundleProductId }, body);
    }
    await onSaved();
  }

  return (
    <StepSection title="묶음권" description="여러 날을 한 장으로 파는 표입니다. 3일권처럼 필요한 것만 만드세요.">
      {bundleProducts.length > 0 && (
        <ul className="flex flex-col gap-sm">
          {bundleProducts.map((bundle) => (
            <li key={bundle.bundleProductId} className="flex flex-col gap-sm rounded-lg border border-border-default p-md">
              <div className="flex items-start gap-sm">
                <div className="flex min-w-0 flex-1 flex-col gap-2xs">
                  <h4 className="text-heading-small text-text-primary">{bundle.name}</h4>
                  <p className="text-body-small text-text-secondary">
                    {[
                      dates
                        .filter(({ dateId }) => bundle.dateIds.includes(dateId))
                        .map(({ date }) => formatMonthDay(date))
                        .join(", "),
                      quantityZones
                        .filter(({ zoneId }) => bundle.zoneIds.includes(zoneId))
                        .map(({ name }) => name)
                        .join(", "),
                    ]
                      .filter(Boolean)
                      .join(" · ")}
                  </p>
                  <BundlePriceText pricing={pricing} bundle={bundle} />
                </div>
                <div className="-my-xs flex">
                  <IconButton
                    label={`${bundle.name} 고치기`}
                    icon={<Pencil aria-hidden className="size-icon-md" />}
                    onClick={() => setEditing(bundle)}
                  />
                  <IconButton
                    label={`${bundle.name} 지우기`}
                    icon={<Trash2 aria-hidden className="size-icon-md" />}
                    onClick={() => remove.run(bundle)}
                  />
                </div>
              </div>
              {bundle.salesHalt && (
                <Banner tone="warning" title={`판매 멈춤 · ${bundle.salesHalt.message}`}>
                  고치기를 눌러 다시 골라 주세요.
                </Banner>
              )}
            </li>
          ))}
        </ul>
      )}
      {unavailable ? (
        <SectionNote>{unavailable}</SectionNote>
      ) : (
        <div>
          <Button
            variant="secondary"
            size="medium"
            leadingIcon={<Plus aria-hidden className="size-icon-md" />}
            onClick={() => setEditing("new")}
          >
            묶음권 만들기
          </Button>
        </div>
      )}
      {editing && (
        <BundleDialog
          pricing={pricing}
          bundle={editing === "new" ? undefined : editing}
          onSave={save}
          onClose={() => setEditing(undefined)}
        />
      )}
    </StepSection>
  );
}

function unavailableReason(hasZones: boolean, hasQuantityZones: boolean, dateCount: number): string | undefined {
  if (!hasZones) {
    return "구역을 먼저 만들어 주세요.";
  }
  if (!hasQuantityZones) {
    return "묶음권은 수량형(스탠딩·전시) 구역에서만 팔 수 있습니다. 이 행사는 지정석이라 회차마다 따로 예매합니다.";
  }
  return dateCount < 2 ? "묶음권은 여는 날이 이틀 이상일 때 만들 수 있습니다." : undefined;
}

/** 할인 전 합계에 줄을 긋고 할인가를 보인다. 회차마다 값이 다르면 가장 싼 조합부터라 "~"를 붙인다 */
function BundlePriceText({ pricing, bundle }: { pricing: Pricing; bundle: Pick<BundleProduct, "dateIds" | "zoneIds" | "discountRate"> }) {
  const cheapest = cheapestBundle(pricing.sessions, bundle);

  return cheapest ? (
    <p className="flex flex-wrap items-baseline gap-x-xs text-body-medium text-text-secondary">
      {bundle.discountRate > 0 && (
        <>
          <s aria-label="할인 전 합계">{formatWon(cheapest.total)}</s>
          <span>{bundle.discountRate}% 할인</span>
        </>
      )}
      <span className="text-heading-small text-text-primary">{formatWon(cheapest.price)}~</span>
    </p>
  ) : null;
}

type BundleDialogProps = {
  pricing: Pricing;
  bundle?: BundleProduct;
  onSave: (body: NewBundleProduct) => Promise<void>;
  onClose: () => void;
};

function BundleDialog({ pricing, bundle, onSave, onClose }: BundleDialogProps) {
  const dates = datesOf(pricing.sessions);
  const zones = pricing.zones.filter(({ kind }) => kind === "QUANTITY");
  // 지워진 날짜와 구역은 고른 것에서 뺀다
  const [dateIds, setDateIds] = useState<ReadonlySet<number>>(
    () => new Set(dates.map(({ dateId }) => dateId).filter((dateId) => !bundle || bundle.dateIds.includes(dateId))),
  );
  const [zoneIds, setZoneIds] = useState<ReadonlySet<number>>(
    () => new Set(zones.map(({ zoneId }) => zoneId).filter((zoneId) => !bundle || bundle.zoneIds.includes(zoneId))),
  );
  /** 주최자가 적은 할인율. 적기 전에는 날짜 수에 맞는 기본값을 따른다 */
  const [ownRate, setOwnRate] = useState(bundle?.discountRate);
  const rate = ownRate ?? defaultBundleRate(pricing.bundleDiscountDefaults, dateIds.size);

  return (
    <FormDialog
      title={bundle ? "묶음권 고치기" : "묶음권 만들기"}
      submitLabel={bundle ? "고치기" : "만들기"}
      onSubmit={(values) =>
        onSave({ name: textOf(values, "name"), dateIds: [...dateIds], zoneIds: [...zoneIds], discountRate: amountOf(textOf(values, "discountRate")) ?? 0 })
      }
      onClose={onClose}
      fieldOfCode={{
        BUNDLE_DATES_TOO_FEW: "dateIds",
        BUNDLE_ZONES_EMPTY: "zoneIds",
        BUNDLE_DISCOUNT_RATE_TOO_HIGH: "discountRate",
        BUNDLE_PRICE_NOT_POSITIVE: "discountRate",
        PRICE_CHANGE_MAKES_DISCOUNTED_PRICE_ZERO: "discountRate",
      }}
    >
      {(fieldErrors) => (
        <>
          <TextField
            size="medium"
            label="이름"
            name="name"
            maxLength={20}
            autoComplete="off"
            placeholder="3일 통권"
            defaultValue={bundle?.name}
            error={fieldErrors.name}
          />
          <CheckboxGroup
            label="포함 날짜"
            helper="하루에 회차가 여럿이면 관객이 예매할 때 회차를 고릅니다"
            options={dates.map(({ dateId, date }) => ({ id: dateId, label: formatMonthDayWeekday(date) }))}
            selected={dateIds}
            onChange={setDateIds}
            error={fieldErrors.dateIds}
          />
          <CheckboxGroup
            label="파는 구역"
            options={zones.map(({ zoneId, name }) => ({ id: zoneId, label: name }))}
            selected={zoneIds}
            onChange={setZoneIds}
            error={fieldErrors.zoneIds}
          />
          <MoneyField
            key={ownRate === undefined ? rate : "own"}
            label="할인율 (%)"
            name="discountRate"
            helper="0~20. 조기예매나 쿠폰과 겹쳐 적용됩니다"
            defaultAmount={rate}
            onAmountChange={(amount) => setOwnRate(amount ?? 0)}
            error={fieldErrors.discountRate}
          />
          <div className="rounded-md bg-bg-subtle p-sm">
            <p className="text-caption text-text-secondary">관객에게 보이는 가격</p>
            {cheapestBundle(pricing.sessions, { dateIds: [...dateIds], zoneIds: [...zoneIds], discountRate: rate }) ? (
              <BundlePriceText pricing={pricing} bundle={{ dateIds: [...dateIds], zoneIds: [...zoneIds], discountRate: rate }} />
            ) : (
              <p className="text-body-small text-text-secondary">날짜와 구역을 고르면 보입니다.</p>
            )}
          </div>
        </>
      )}
    </FormDialog>
  );
}
