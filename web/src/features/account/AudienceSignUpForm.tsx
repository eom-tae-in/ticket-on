"use client";

import { useState } from "react";
import { digitsOf, toIsoDate } from "@/shared/lib/digits";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { TextField } from "@/shared/ui/TextField";
import { signUpAudience } from "./accountApi";
import { LOGIN_PAGE, withReturnPath } from "./accountPages";
import { areRequiredConsentsAgreed, ConsentFields, NO_CONSENTS } from "./ConsentFields";
import { BirthDateField, PhoneNumberField } from "./DigitsFields";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";
import { FIELD_OF_SIGN_UP_ERROR } from "./signUpErrors";
import { VerificationMailSent } from "./VerificationMailSent";

const REQUIRED_FIELDS = ["name", "birthDate", "phoneNumber", "email", "password"];

/** 관객 회원가입 */
export function AudienceSignUpForm({ returnPath }: { returnPath?: string }) {
  const [consents, setConsents] = useState(NO_CONSENTS);
  const [filled, setFilled] = useState(false);
  const [signedUpEmail, setSignedUpEmail] = useState<string>();

  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (values: FormData) => {
      const email = textOf(values, "email");
      await signUpAudience({
        name: textOf(values, "name"),
        birthDate: toIsoDate(textOf(values, "birthDate")),
        phoneNumber: textOf(values, "phoneNumber"),
        email,
        password: textOf(values, "password"),
        ...consents,
      });
      setSignedUpEmail(email);
    },
    { fieldOfCode: FIELD_OF_SIGN_UP_ERROR },
  );

  if (signedUpEmail) {
    return <VerificationMailSent kind="audience" email={signedUpEmail} loginHref={withReturnPath(LOGIN_PAGE.audience, returnPath)} />;
  }
  return (
    <Form
      onSubmit={submit}
      onValuesChange={(values) => setFilled(areAllFilled(values, REQUIRED_FIELDS) && digitsOf(textOf(values, "birthDate")).length === 8)}
      fieldErrors={fieldErrors}
      className="flex flex-1 flex-col gap-md"
    >
      <p className="text-body-medium text-text-secondary">예매·검표·알림에 꼭 필요한 네 가지만 받습니다.</p>
      <TextField
        label="이름"
        name="name"
        autoComplete="name"
        helper="현장에서 폰이 꺼졌을 때 이름으로 찾습니다"
        error={fieldErrors.name}
      />
      <BirthDateField helper="연령 제한 확인과 연령대 통계(집계)에 씁니다" error={fieldErrors.birthDate} />
      <PhoneNumberField helper="본인 번호를 적어 주세요. 공연 변경 안내를 문자로 보냅니다" error={fieldErrors.phoneNumber} />
      <TextField
        label="이메일"
        name="email"
        type="email"
        autoComplete="email"
        helper="가입하면 인증 메일을 보냅니다 · 24시간 안에 눌러 주세요"
        error={fieldErrors.email}
      />
      <TextField
        label="비밀번호"
        name="password"
        type="password"
        autoComplete="new-password"
        placeholder="8자 이상"
        error={fieldErrors.password}
      />
      <ConsentFields consents={consents} onChange={setConsents} />
      <BottomAction>
        <FormError error={formError} />
        <Button type="submit" fullWidth pending={pending} disabled={!filled || !areRequiredConsentsAgreed(consents)}>
          가입하기
        </Button>
      </BottomAction>
    </Form>
  );
}
