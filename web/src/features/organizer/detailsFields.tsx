import type { ReactNode } from "react";
import type { components } from "@/shared/api/schema";
import { textOf } from "@/shared/lib/fieldValues";
import { Select } from "@/shared/ui/Select";
import { TextField } from "@/shared/ui/TextField";
import { BANK_NAMES } from "./bankNames";

type Schemas = components["schemas"];

export const BUSINESS_FIELD_NAMES = [
  "tradeName",
  "representativeName",
  "businessAddress",
  "businessPhoneNumber",
  "businessRegistrationNumber",
] as const;
export const SETTLEMENT_ACCOUNT_FIELD_NAMES = ["bankName", "accountNumber", "accountHolder"] as const;

type FieldsProps = {
  /** 칸 이름 앞에 붙는 묶음 — 신청서의 "businessInformation." */
  prefix?: string;
  fieldErrors: Readonly<Record<string, string>>;
};

/** 사업자 정보 다섯 칸 — 신청서와 변경 요청이 함께 쓴다 */
export function BusinessFields({
  prefix = "",
  fieldErrors,
  current,
}: FieldsProps & { current?: Schemas["ChangeBusinessInformationRequest"] | null }) {
  const field = (name: (typeof BUSINESS_FIELD_NAMES)[number]) =>
    ({ size: "medium", name: prefix + name, defaultValue: current?.[name], error: fieldErrors[prefix + name] }) as const;

  return (
    <div className="flex flex-col gap-md">
      <SideBySide>
        <TextField {...field("tradeName")} label="상호" />
        <TextField {...field("representativeName")} label="대표자 성명" />
      </SideBySide>
      <TextField {...field("businessAddress")} label="사업장 주소" />
      <SideBySide>
        <TextField {...field("businessPhoneNumber")} label="사업장 전화번호" type="tel" />
        <TextField {...field("businessRegistrationNumber")} label="사업자등록번호" inputMode="numeric" placeholder="숫자 10자리" />
      </SideBySide>
    </div>
  );
}

/** 정산 계좌 세 칸 — 신청서와 변경 요청이 함께 쓴다 */
export function SettlementAccountFields({ prefix = "", fieldErrors }: FieldsProps) {
  return (
    <div className="flex flex-col gap-md">
      <SideBySide>
        <Select
          size="medium"
          label="정산 은행"
          name={`${prefix}bankName`}
          placeholder="은행 선택"
          options={BANK_NAMES.map((name) => ({ value: name, label: name }))}
          error={fieldErrors[`${prefix}bankName`]}
        />
        <TextField
          size="medium"
          label="계좌번호"
          name={`${prefix}accountNumber`}
          inputMode="numeric"
          autoComplete="off"
          placeholder="- 없이 숫자만"
          error={fieldErrors[`${prefix}accountNumber`]}
        />
      </SideBySide>
      <TextField
        size="medium"
        label="예금주"
        name={`${prefix}accountHolder`}
        autoComplete="off"
        error={fieldErrors[`${prefix}accountHolder`]}
      />
    </div>
  );
}

export function SideBySide({ children }: { children: ReactNode }) {
  return <div className="grid items-start gap-md md:grid-cols-2">{children}</div>;
}

export function businessInformationOf(values: FormData, prefix = ""): Schemas["ChangeBusinessInformationRequest"] {
  const text = (name: (typeof BUSINESS_FIELD_NAMES)[number]) => textOf(values, prefix + name);
  return {
    tradeName: text("tradeName"),
    representativeName: text("representativeName"),
    businessAddress: text("businessAddress"),
    businessPhoneNumber: text("businessPhoneNumber"),
    businessRegistrationNumber: text("businessRegistrationNumber"),
  };
}

export function settlementAccountOf(values: FormData, prefix = ""): Schemas["ChangeSettlementAccountRequest"] {
  const text = (name: (typeof SETTLEMENT_ACCOUNT_FIELD_NAMES)[number]) => textOf(values, prefix + name);
  return { bankName: text("bankName"), accountNumber: text("accountNumber"), accountHolder: text("accountHolder") };
}
