"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { Plus } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { withScheme } from "@/shared/lib/links";
import { useSubmit } from "@/shared/lib/useSubmit";
import { QueryView } from "@/shared/layout/QueryView";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import {
  BUSINESS_FIELD_NAMES,
  BusinessFields,
  businessInformationOf,
  SETTLEMENT_ACCOUNT_FIELD_NAMES,
  SettlementAccountFields,
  settlementAccountOf,
  SideBySide,
} from "./detailsFields";
import { EntryPage, EntryTitle } from "./EntryPage";
import { getOrganizerHome, ORGANIZER_HOME_KEY, submitApplication, type OrganizerApplication, type OrganizerHome } from "./organizerApi";
import { ORGANIZER_HOME_PAGE } from "./organizerPages";

const REQUIRED_FIELDS = [
  "name",
  "contactPhoneNumber",
  "email",
  "eventHistoryOrPlan",
  ...SETTLEMENT_ACCOUNT_FIELD_NAMES.map((name) => `settlementAccount.${name}`),
];
/** 사업자만 적는 칸 — 다섯 모두 채워야 한다(docs/01 "신청 항목") */
const BUSINESS_FIELDS = BUSINESS_FIELD_NAMES.map((name) => `businessInformation.${name}`);

/** 닫은 주최자 다시 열기 신청서. 다시 열 수 없는 주최자면 새 주최자 신청서를 보인다 */
export function ReopeningForm({ organizerId }: { organizerId: string }) {
  const home = useQuery({ queryKey: ORGANIZER_HOME_KEY, queryFn: getOrganizerHome });

  return (
    <QueryView query={home}>
      {(data) => <ApplicationForm reopening={data.reopenableOrganizers.find((closed) => String(closed.organizerId) === organizerId)} />}
    </QueryView>
  );
}

type ApplicationFormProps = { reopening?: OrganizerHome["reopenableOrganizers"][number] };

/** 주최자 신청서. 내면 주최 관리 첫 화면이 "심사 중"으로 바뀐다 */
export function ApplicationForm({ reopening }: ApplicationFormProps) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [organizerType, setOrganizerType] = useState<OrganizerApplication["organizerType"]>("GROUP");
  const [businessStatus, setBusinessStatus] = useState<OrganizerApplication["businessStatus"]>("NON_BUSINESS");
  const [linkCount, setLinkCount] = useState(1);
  const [values, setValues] = useState<FormData>();
  const isBusiness = businessStatus === "BUSINESS";
  const filled = !!values && areAllFilled(values, isBusiness ? [...REQUIRED_FIELDS, ...BUSINESS_FIELDS] : REQUIRED_FIELDS);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (submitted: FormData) => {
    await submitApplication({
      ...toApplication(submitted, organizerType, businessStatus),
      reopeningOrganizerId: reopening?.organizerId,
    });
    await queryClient.invalidateQueries({ queryKey: ORGANIZER_HOME_KEY });
    router.push(ORGANIZER_HOME_PAGE);
  });
  const linkErrors = Object.entries(fieldErrors).filter(([field]) => field.startsWith("websiteAndSnsLinks"));

  return (
    <EntryPage>
      <EntryTitle title={reopening ? `${reopening.organizerName} 다시 열기` : "주최자 신청"}>
        심사는 {'"실제로 있고 연락이 닿는 주최자인가"'}만 봅니다.{" "}
        {reopening ? "승인되면 지난 행사와 이력이 이어집니다." : "공연이 좋은지는 보지 않습니다."}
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
          defaultValue={reopening?.organizerName}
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
          {isBusiness && (
            <div className="pb-sm">
              <BusinessFields prefix="businessInformation." fieldErrors={fieldErrors} />
            </div>
          )}
          <RadioField
            name="businessStatus"
            label="비사업자 (개인·동아리·동호회)"
            description="행사 페이지에는 안내 문구만 표시하고, 분쟁 시 요청에 따라 관리자가 연락처를 제공합니다"
            checked={!isBusiness}
            onChange={() => setBusinessStatus("NON_BUSINESS")}
          />
        </RadioGroup>
        <div className="flex flex-col gap-md">
          <SettlementAccountFields prefix="settlementAccount." fieldErrors={fieldErrors} />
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

const LINK_FIELD = "websiteAndSnsLinks";

function toApplication(
  values: FormData,
  organizerType: OrganizerApplication["organizerType"],
  businessStatus: OrganizerApplication["businessStatus"],
): OrganizerApplication {
  return {
    organizerType,
    name: textOf(values, "name"),
    contactPhoneNumber: textOf(values, "contactPhoneNumber"),
    email: textOf(values, "email"),
    websiteAndSnsLinks: filledLinks(values).map(({ text }) => withScheme(text)),
    eventHistoryOrPlan: textOf(values, "eventHistoryOrPlan"),
    businessStatus,
    businessInformation: businessStatus === "BUSINESS" ? businessInformationOf(values, "businessInformation.") : undefined,
    settlementAccount: settlementAccountOf(values, "settlementAccount."),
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
