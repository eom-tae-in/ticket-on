"use client";

import Link from "next/link";
import { CheckboxField } from "@/shared/ui/CheckboxField";

export type Consents = {
  termsOfServiceAgreed: boolean;
  personalInformationCollectionAgreed: boolean;
  minimumAgeConfirmed: boolean;
  marketingAgreed: boolean;
};

export const NO_CONSENTS: Consents = {
  termsOfServiceAgreed: false,
  personalInformationCollectionAgreed: false,
  minimumAgeConfirmed: false,
  marketingAgreed: false,
};

function requiredOf({ termsOfServiceAgreed, personalInformationCollectionAgreed, minimumAgeConfirmed }: Consents): boolean[] {
  return [termsOfServiceAgreed, personalInformationCollectionAgreed, minimumAgeConfirmed];
}

export function areRequiredConsentsAgreed(consents: Consents): boolean {
  return requiredOf(consents).every(Boolean);
}

/**
 * 가입 동의. "필수 항목 모두 동의"는 필수 셋만 묶는다. 서두르다 광고 수신까지 동의하지 않게 선택 항목은 따로 고른다(docs/01).
 */
export function ConsentFields({ consents, onChange }: { consents: Consents; onChange: (consents: Consents) => void }) {
  const allAgreed = areRequiredConsentsAgreed(consents);
  const someAgreed = requiredOf(consents).some(Boolean);

  function agreeAll(agreed: boolean) {
    onChange({ ...consents, termsOfServiceAgreed: agreed, personalInformationCollectionAgreed: agreed, minimumAgeConfirmed: agreed });
  }

  return (
    <fieldset className="rounded-lg bg-bg-subtle p-sm">
      <legend className="sr-only">가입 동의</legend>
      <div className="flex flex-col gap-2xs">
        <CheckboxField
          label="필수 항목 모두 동의"
          emphasized
          checked={allAgreed}
          indeterminate={someAgreed && !allAgreed}
          onChange={(event) => agreeAll(event.target.checked)}
        />
        <hr className="border-border-default" />
        <CheckboxField
          label="[필수] 서비스 이용약관"
          checked={consents.termsOfServiceAgreed}
          onChange={(event) => onChange({ ...consents, termsOfServiceAgreed: event.target.checked })}
          trailing={<DocumentLink href="/terms" name="서비스 이용약관" />}
        />
        <CheckboxField
          label="[필수] 개인정보 수집·이용"
          description="이름·생년월일·이메일·휴대폰 — 예매, 검표, 알림, 연령 확인, 연령대 통계(집계)"
          checked={consents.personalInformationCollectionAgreed}
          onChange={(event) => onChange({ ...consents, personalInformationCollectionAgreed: event.target.checked })}
          trailing={<DocumentLink href="/privacy" name="개인정보처리방침" />}
        />
        <CheckboxField
          label="[필수] 만 14세 이상입니다"
          checked={consents.minimumAgeConfirmed}
          onChange={(event) => onChange({ ...consents, minimumAgeConfirmed: event.target.checked })}
        />
        <CheckboxField
          label="[선택] 신규 행사 소식 받기 (이메일)"
          checked={consents.marketingAgreed}
          onChange={(event) => onChange({ ...consents, marketingAgreed: event.target.checked })}
        />
      </div>
    </fieldset>
  );
}

/** 적던 내용이 사라지지 않게 새 창으로 연다 */
function DocumentLink({ href, name }: { href: string; name: string }) {
  return (
    <Link
      href={href}
      target="_blank"
      aria-label={`${name} 보기 (새 창)`}
      className="flex h-control-md shrink-0 items-center px-xs text-label-small text-text-brand"
    >
      보기
    </Link>
  );
}
