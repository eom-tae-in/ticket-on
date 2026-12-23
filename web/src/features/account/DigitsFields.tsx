"use client";

import type { InputEvent } from "react";
import { DATE_FORMAT, formatDigitsInput, PHONE_NUMBER_FORMAT, type DigitFormat } from "@/shared/lib/digits";
import { TextField } from "@/shared/ui/TextField";

type Props = { helper?: string; error?: string };

function formatWith(format: DigitFormat) {
  return (event: InputEvent<HTMLInputElement>) => {
    // 한글처럼 글자를 조합하는 중에는 건드리지 않는다
    if (!event.nativeEvent.isComposing) {
      formatDigitsInput(event.currentTarget, format);
    }
  };
}

/** 생년월일. 여덟 숫자만 치면 되게 점은 알아서 넣는다 */
export function BirthDateField(props: Props) {
  return (
    <TextField
      {...props}
      label="생년월일"
      name="birthDate"
      inputMode="numeric"
      autoComplete="bday"
      placeholder="1998. 04. 02"
      onInput={formatWith(DATE_FORMAT)}
    />
  );
}

export function PhoneNumberField(props: Props) {
  return (
    <TextField
      {...props}
      label="휴대폰 번호"
      name="phoneNumber"
      type="tel"
      autoComplete="tel-national"
      placeholder="010-0000-0000"
      onInput={formatWith(PHONE_NUMBER_FORMAT)}
    />
  );
}
