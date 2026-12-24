"use client";

import { useState } from "react";
import { textOf } from "@/shared/lib/fieldValues";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextField } from "@/shared/ui/TextField";
import type { Discount, DiscountPeriod } from "./eventSetupApi";
import { amountOf, MoneyField } from "./MoneyField";
import { firstDateOf, lastDateOf, toDiscountPeriod } from "./prices";

type FieldErrors = Readonly<Record<string, string>>;

/** 할인 방식과 값. 정률은 퍼센트, 정액은 원 */
export function DiscountFields({ discount, fieldErrors }: { discount?: Discount; fieldErrors: FieldErrors }) {
  const [method, setMethod] = useState<Discount["method"]>(discount?.method ?? "RATE");
  const savedValue = discount?.method === method ? discount.value : undefined;

  return (
    <>
      <RadioGroup label="할인 방식">
        <RadioField name="discountMethod" value="RATE" label="정률 (%)" checked={method === "RATE"} onChange={() => setMethod("RATE")} />
        <RadioField
          name="discountMethod"
          value="FIXED_AMOUNT"
          label="정액 (원)"
          checked={method === "FIXED_AMOUNT"}
          onChange={() => setMethod("FIXED_AMOUNT")}
        />
      </RadioGroup>
      <MoneyField
        key={method}
        label={method === "RATE" ? "할인율 (%)" : "할인 금액 (원)"}
        name="discountValue"
        helper={method === "RATE" ? "1~99. 할인한 가격은 100원 단위로 내립니다" : "표 한 장에서 빼는 금액입니다"}
        defaultAmount={savedValue}
        error={fieldErrors["discount.value"] ?? fieldErrors.discount}
      />
    </>
  );
}

export function discountOf(values: FormData): Discount {
  return {
    method: textOf(values, "discountMethod") === "FIXED_AMOUNT" ? "FIXED_AMOUNT" : "RATE",
    value: amountOf(textOf(values, "discountValue")) ?? 0,
  };
}

type PeriodFieldsProps = {
  /** 고치는 할인의 기간이나 처음에 채워 둘 기간 */
  period: DiscountPeriod;
  /** 서버가 기간을 부르는 이름 */
  serverName: "period" | "validity";
  fieldErrors: FieldErrors;
};

/** 시작일과 종료일. 종료일이 끝날 때까지 쓸 수 있다 */
export function PeriodFields({ period, serverName, fieldErrors }: PeriodFieldsProps) {
  return (
    <div className="grid grid-cols-2 items-start gap-md">
      <TextField
        size="medium"
        type="date"
        label="시작일"
        name="firstDate"
        defaultValue={firstDateOf(period)}
        error={fieldErrors[`${serverName}.startsAt`]}
      />
      <TextField
        size="medium"
        type="date"
        label="종료일"
        name="lastDate"
        helper="이날 밤 12시까지"
        defaultValue={lastDateOf(period)}
        error={fieldErrors[`${serverName}.endsAt`] ?? fieldErrors[serverName]}
      />
    </div>
  );
}

export function periodOf(values: FormData): DiscountPeriod {
  return toDiscountPeriod(textOf(values, "firstDate"), textOf(values, "lastDate"));
}
