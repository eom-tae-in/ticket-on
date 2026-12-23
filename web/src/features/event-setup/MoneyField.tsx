"use client";

import { useState, type ComponentProps } from "react";
import { digitsOf } from "@/shared/lib/digits";
import { formatNumber } from "@/shared/lib/money";
import { TextField } from "@/shared/ui/TextField";

type MoneyFieldProps = Omit<ComponentProps<typeof TextField>, "type" | "inputMode" | "size" | "defaultValue" | "value" | "onChange"> & {
  defaultAmount?: number | null;
  onAmountChange?: (amount: number | undefined) => void;
};

/** 원 단위 금액 칸. 적는 동안 세 자리마다 쉼표를 넣는다 */
export function MoneyField({ defaultAmount, onAmountChange, helper = "원", ...rest }: MoneyFieldProps) {
  const [text, setText] = useState(defaultAmount ? formatNumber(defaultAmount) : "");

  return (
    <TextField
      {...rest}
      size="medium"
      inputMode="numeric"
      autoComplete="off"
      helper={helper}
      value={text}
      onChange={(event) => {
        const amount = amountOf(event.target.value);
        setText(amount === undefined ? "" : formatNumber(amount));
        onAmountChange?.(amount);
      }}
    />
  );
}

/** "40,000" → 40000. 숫자가 없으면 undefined */
export function amountOf(text: string): number | undefined {
  const digits = digitsOf(text).slice(0, 12);
  return digits ? Number(digits) : undefined;
}
