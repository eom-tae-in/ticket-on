"use client";

import { useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState, type ReactNode } from "react";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Select } from "@/shared/ui/Select";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { BANK_NAMES } from "./bankNames";
import { EntryPage, EntryTitle } from "./EntryPage";
import { ORGANIZER_HOME_KEY, submitApplication, type OrganizerApplication } from "./organizerApi";
import { ORGANIZER_HOME_PAGE } from "./organizerPages";

const REQUIRED_FIELDS = [
  "name",
  "contactPhoneNumber",
  "email",
  "eventHistoryOrPlan",
  "settlementAccount.bankName",
  "settlementAccount.accountNumber",
  "settlementAccount.accountHolder",
];
/** 사업자만 적는 칸 — 다섯 모두 채워야 한다(docs/01 "신청 항목") */
const BUSINESS_FIELDS = [
  "businessInformation.tradeName",
  "businessInformation.representativeName",
  "businessInformation.businessAddress",
  "businessInformation.businessPhoneNumber",
  "businessInformation.businessRegistrationNumber",
];

/** 새 주최자 신청서. 내면 주최 관리 첫 화면이 "심사 중"으로 바뀐다 */
export function ApplicationForm() {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [organizerType, setOrganizerType] = useState<OrganizerApplication["organizerType"]>("GROUP");
  const [businessStatus, setBusinessStatus] = useState<OrganizerApplication["businessStatus"]>("NON_BUSINESS");
  const [linkCount, setLinkCount] = useState(1);
  const [values, setValues] = useState<FormData>();
  const isBusiness = businessStatus === "BUSINESS";
  const filled = !!values && areAllFilled(values, isBusiness ? [...REQUIRED_FIELDS, ...BUSINESS_FIELDS] : REQUIRED_FIELDS);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (submitted: FormData) => {
    await submitApplication(toApplication(submitted, organizerType, businessStatus));
    await queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY });
    router.push(ORGANIZER_HOME_PAGE);
  });
  const linkErrors = Object.entries(fieldErrors).filter(([field]) => field.startsWith("websiteAndSnsLinks"));

  return (
    <EntryPage>
      <EntryTitle title="주최자 신청">
        심사는 {'"실제로 있고 연락이 닿는 주최자인가"'}만 봅니다. 공연이 좋은지는 보지 않습니다.
      </EntryTitle>
      <Form
        onSubmit={submit}
        onValuesChange={setValues}
        fieldErrors={fieldErrors}
        className="flex flex-col gap-xl"
      >
        <RadioGroup label="주최자 구분" error={fieldErrors.organizerType}>
          <RadioField
            name="organizerType"
            label="단체"
            checked={organizerType === "GROUP"}
            onChange={() => setOrganizerType("GROUP")}
          />
          <RadioField
            name="organizerType"
            label="개인"
            checked={organizerType === "INDIVIDUAL"}
            onChange={() => setOrganizerType("INDIVIDUAL")}
          />
        </RadioGroup>
        <TextField
          size="medium"
          label={organizerType === "GROUP" ? "단체명" : "이름"}
          name="name"
          error={fieldErrors.name}
        />
        <SideBySide>
          <TextField
            size="medium"
            label="담당자 연락처"
            name="contactPhoneNumber"
            type="tel"
            autoComplete="tel"
            helper="심사 때 실제로 전화합니다"
            error={fieldErrors.contactPhoneNumber}
          />
          <TextField
            size="medium"
            label="이메일"
            name="email"
            type="email"
            autoComplete="email"
            helper="결과를 이 주소로 알려 드립니다"
            error={fieldErrors.email}
          />
        </SideBySide>
        <div className="flex flex-col items-start gap-xs">
          {Array.from({ length: linkCount }, (_, index) => (
            <TextField
              key={index}
              size="medium"
              label={index === 0 ? "홈페이지·SNS 링크 (선택)" : `홈페이지·SNS 링크 ${index + 1}`}
              name={LINK_FIELD}
              inputMode="url"
              placeholder="instagram.com/…"
              helper={index === 0 ? "실제로 활동하는지 확인하는 데 가장 도움이 됩니다" : undefined}
              error={linkErrors.find(([field]) => field.includes(`[${filledLinkIndex(values, index)}]`))?.[1]}
            />
          ))}
          <div className="-ms-md">
            <Button
              variant="tertiary"
              size="medium"
              leadingIcon={<Plus aria-hidden className="size-icon-md" />}
              onClick={() => setLinkCount(linkCount + 1)}
            >
              링크 더하기
            </Button>
          </div>
        </div>
        <TextArea
          label="지난 행사 또는 계획"
          name="eventHistoryOrPlan"
          placeholder="언제 어디서 무엇을 했는지, 처음이면 무엇을 하려는지 적어 주세요"
          error={fieldErrors.eventHistoryOrPlan}
        />
        <RadioGroup label="사업자 여부" stacked error={fieldErrors.businessStatus}>
          <RadioField
            name="businessStatus"
            label="사업자"
            description="상호·대표자·주소·전화·사업자등록번호를 받아 행사 페이지에 공개합니다"
            checked={isBusiness}
            onChange={() => setBusinessStatus("BUSINESS")}
          />
          {isBusiness && <BusinessFields fieldErrors={fieldErrors} />}
          <RadioField
            name="businessStatus"
            label="비사업자 (개인·동아리·동호회)"
            description="행사 페이지에는 안내 문구만 표시하고, 분쟁 시 요청에 따라 관리자가 연락처를 제공합니다"
            checked={!isBusiness}
            onChange={() => setBusinessStatus("NON_BUSINESS")}
          />
        </RadioGroup>
        <div className="flex flex-col gap-md">
          <SideBySide>
            <Select
              size="medium"
              label="정산 은행"
              name="settlementAccount.bankName"
              placeholder="은행 선택"
              options={BANK_NAMES.map((name) => ({ value: name, label: name }))}
              error={fieldErrors["settlementAccount.bankName"]}
            />
            <TextField
              size="medium"
              label="계좌번호"
              name="settlementAccount.accountNumber"
              inputMode="numeric"
              autoComplete="off"
              placeholder="- 없이 숫자만"
              error={fieldErrors["settlementAccount.accountNumber"]}
            />
          </SideBySide>
          <TextField
            size="medium"
            label="예금주"
            name="settlementAccount.accountHolder"
            autoComplete="off"
            error={fieldErrors["settlementAccount.accountHolder"]}
          />
          <p className="text-caption text-text-secondary">승인 뒤 계좌를 바꾸면 관리자가 확인한 다음 적용됩니다.</p>
        </div>
        <FormError error={formError} />
        <div className="flex justify-end">
          <Button type="submit" size="medium" pending={pending} disabled={!filled}>
            신청하기
          </Button>
        </div>
      </Form>
    </EntryPage>
  );
}

function BusinessFields({ fieldErrors }: { fieldErrors: Readonly<Record<string, string>> }) {
  const errorOf = (field: string) => fieldErrors[`businessInformation.${field}`];

  return (
    <div className="flex flex-col gap-md pb-sm">
      <SideBySide>
        <TextField size="medium" label="상호" name="businessInformation.tradeName" error={errorOf("tradeName")} />
        <TextField
          size="medium"
          label="대표자 성명"
          name="businessInformation.representativeName"
          error={errorOf("representativeName")}
        />
      </SideBySide>
      <TextField size="medium" label="사업장 주소" name="businessInformation.businessAddress" error={errorOf("businessAddress")} />
      <SideBySide>
        <TextField
          size="medium"
          label="사업장 전화번호"
          name="businessInformation.businessPhoneNumber"
          type="tel"
          error={errorOf("businessPhoneNumber")}
        />
        <TextField
          size="medium"
          label="사업자등록번호"
          name="businessInformation.businessRegistrationNumber"
          inputMode="numeric"
          placeholder="숫자 10자리"
          error={errorOf("businessRegistrationNumber")}
        />
      </SideBySide>
    </div>
  );
}

function SideBySide({ children }: { children: ReactNode }) {
  return <div className="grid items-start gap-md md:grid-cols-2">{children}</div>;
}

const LINK_FIELD = "websiteAndSnsLinks";

function toApplication(
  values: FormData,
  organizerType: OrganizerApplication["organizerType"],
  businessStatus: OrganizerApplication["businessStatus"],
): OrganizerApplication {
  const business = (field: string) => textOf(values, `businessInformation.${field}`);
  const account = (field: string) => textOf(values, `settlementAccount.${field}`);

  return {
    organizerType,
    name: textOf(values, "name"),
    contactPhoneNumber: textOf(values, "contactPhoneNumber"),
    email: textOf(values, "email"),
    websiteAndSnsLinks: filledLinks(values).map(({ text }) => withScheme(text)),
    eventHistoryOrPlan: textOf(values, "eventHistoryOrPlan"),
    businessStatus,
    businessInformation:
      businessStatus === "BUSINESS"
        ? {
            tradeName: business("tradeName"),
            representativeName: business("representativeName"),
            businessAddress: business("businessAddress"),
            businessPhoneNumber: business("businessPhoneNumber"),
            businessRegistrationNumber: business("businessRegistrationNumber"),
          }
        : undefined,
    settlementAccount: {
      bankName: account("bankName"),
      accountNumber: account("accountNumber"),
      accountHolder: account("accountHolder"),
    },
  };
}

/** 비워 둔 링크 칸은 보내지 않는다. 그래서 서버가 말하는 순서와 화면의 칸 순서가 다를 수 있다 */
function filledLinks(values: FormData) {
  return values
    .getAll(LINK_FIELD)
    .map((value, inputIndex) => ({ text: String(value).trim(), inputIndex }))
    .filter(({ text }) => text !== "");
}

function filledLinkIndex(values: FormData | undefined, inputIndex: number): number {
  return values ? filledLinks(values).findIndex((link) => link.inputIndex === inputIndex) : -1;
}

/** instagram.com/…처럼 앞을 빼고 적어도 받는다 */
function withScheme(link: string): string {
  return /^https?:\/\//i.test(link) ? link : `https://${link}`;
}
