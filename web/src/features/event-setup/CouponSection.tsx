"use client";

import { EllipsisVertical, Plus } from "lucide-react";
import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { koreanToday } from "@/shared/lib/koreanTime";
import { formatDiscount, formatNumber } from "@/shared/lib/money";
import { useAction } from "@/shared/lib/useAction";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { IconButton } from "@/shared/ui/IconButton";
import { Menu } from "@/shared/ui/Menu";
import { Table, TableCell, TableRow } from "@/shared/ui/Table";
import { TextField } from "@/shared/ui/TextField";
import { DiscountFields, discountOf, PeriodFields, periodOf } from "./DiscountFields";
import { changeCoupon, issueCoupon, removeCoupon, type Coupon, type EventPath, type NewCoupon, type Pricing } from "./eventSetupApi";
import { FormDialog } from "@/shared/ui/FormDialog";
import { amountOf, MoneyField } from "./MoneyField";
import { formatDiscountPeriod, toDiscountPeriod } from "./prices";
import { StepSection } from "./SetupFrame";

type CouponSectionProps = { path: EventPath; pricing: Pricing; onSaved: () => Promise<unknown> };

/** 쿠폰 — 관객이 결제하기 전에 적는 코드 */
export function CouponSection({ path, pricing: { coupons, sessions }, onSaved }: CouponSectionProps) {
  const [editing, setEditing] = useState<Coupon | "new">();
  const lastSessionDate = sessions.map(({ date }) => date).sort().at(-1);
  const remove = useAction(async ({ couponId }: Coupon) => {
    await removeCoupon({ ...path, couponId });
    await onSaved();
  });

  async function save({ code, ...settings }: NewCoupon) {
    if (editing === "new") {
      await issueCoupon(path, { code, ...settings });
    } else if (editing) {
      await changeCoupon({ ...path, couponId: editing.couponId }, settings);
    }
    await onSaved();
  }

  return (
    <StepSection title="쿠폰">
      {coupons.length > 0 && (
        <Table
          label="쿠폰"
          columns={[{ label: "코드" }, { label: "할인" }, { label: "횟수" }, { label: "기간" }, { label: "메뉴", hidden: true, width: "w-[60px]" }]}
        >
          {coupons.map((coupon) => (
            <TableRow key={coupon.couponId}>
              <TableCell primary>{coupon.code}</TableCell>
              <TableCell>
                {coupon.discount.method === "RATE" ? "정률" : "정액"} {formatDiscount(coupon.discount)}
              </TableCell>
              <TableCell>
                선착순 {formatNumber(coupon.usageLimit)}회{coupon.onePerPerson && " · 1인 1회"}
              </TableCell>
              <TableCell>{formatDiscountPeriod(coupon.validity)}</TableCell>
              <TableCell align="end">
                <Menu
                  label={`${coupon.code} 쿠폰`}
                  align="end"
                  items={[
                    { label: "고치기", onSelect: () => setEditing(coupon) },
                    { label: "지우기", onSelect: () => remove.run(coupon) },
                  ]}
                  trigger={(button) => (
                    <IconButton {...button} label={`${coupon.code} 메뉴`} icon={<EllipsisVertical aria-hidden className="size-icon-lg" />} />
                  )}
                />
              </TableCell>
            </TableRow>
          ))}
        </Table>
      )}
      <div>
        <Button variant="secondary" size="medium" leadingIcon={<Plus aria-hidden className="size-icon-md" />} onClick={() => setEditing("new")}>
          쿠폰 만들기
        </Button>
      </div>
      {editing && (
        <CouponDialog
          coupon={editing === "new" ? undefined : editing}
          lastSessionDate={lastSessionDate}
          onSave={save}
          onClose={() => setEditing(undefined)}
        />
      )}
    </StepSection>
  );
}

type CouponDialogProps = {
  coupon?: Coupon;
  /** 유효 기간의 끝을 채워 둘 마지막 공연일 */
  lastSessionDate?: string;
  onSave: (coupon: NewCoupon) => Promise<void>;
  onClose: () => void;
};

function CouponDialog({ coupon, lastSessionDate, onSave, onClose }: CouponDialogProps) {
  const [onePerPerson, setOnePerPerson] = useState(coupon?.onePerPerson ?? true);
  const [today] = useState(() => koreanToday());
  const lastDate = lastSessionDate && lastSessionDate > today ? lastSessionDate : today;

  return (
    <FormDialog
      title={coupon ? `${coupon.code} 고치기` : "쿠폰 만들기"}
      submitLabel={coupon ? "고치기" : "만들기"}
      onSubmit={(values) =>
        onSave({
          code: coupon?.code ?? textOf(values, "code"),
          discount: discountOf(values),
          usageLimit: amountOf(textOf(values, "usageLimit")) ?? 0,
          onePerPerson,
          validity: periodOf(values),
        })
      }
      onClose={onClose}
      fieldOfCode={{
        COUPON_CODE_ALREADY_TAKEN: "code",
        DISCOUNT_MAKES_PRICE_ZERO: "discount.value",
        COUPON_USAGE_LIMIT_BELOW_USED: "usageLimit",
      }}
    >
      {(fieldErrors) => (
        <>
          {!coupon && (
            <TextField
              size="medium"
              label="코드"
              name="code"
              maxLength={20}
              autoComplete="off"
              autoCapitalize="characters"
              placeholder="FRIEND10"
              helper="공백 없이 20자까지. 만든 뒤에는 바꿀 수 없습니다"
              error={fieldErrors.code}
            />
          )}
          <DiscountFields discount={coupon?.discount} fieldErrors={fieldErrors} />
          <MoneyField
            label="사용 횟수 (회)"
            name="usageLimit"
            helper="먼저 쓴 이만큼만 쓸 수 있습니다"
            defaultAmount={coupon?.usageLimit}
            error={fieldErrors.usageLimit}
          />
          <CheckboxField label="한 사람이 한 번만" checked={onePerPerson} onChange={() => setOnePerPerson(!onePerPerson)} />
          <PeriodFields period={coupon?.validity ?? toDiscountPeriod(today, lastDate)} serverName="validity" fieldErrors={fieldErrors} />
        </>
      )}
    </FormDialog>
  );
}
