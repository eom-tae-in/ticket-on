"use client";

import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { digitsOf, toIsoDate } from "@/shared/lib/digits";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { TextField } from "@/shared/ui/TextField";
import { getOAuthResult, signUpWithOAuth, type OAuthLoginResult } from "./accountApi";
import { LOGIN_PAGE, PROVIDER_NAMES, withReturnPath } from "./accountPages";
import { areRequiredConsentsAgreed, ConsentFields, NO_CONSENTS } from "./ConsentFields";
import { BirthDateField, PhoneNumberField } from "./DigitsFields";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";
import { FIELD_OF_SIGN_UP_ERROR } from "./signUpErrors";
import { VerificationMailSent } from "./VerificationMailSent";

type PendingSignUp = NonNullable<OAuthLoginResult["pendingSignUp"]>;

/**
 * 카카오·구글로 처음 온 관객의 추가 정보 입력.
 *
 * 받은 이름은 칸에 채워 두고 고칠 수 있게 한다. 구글 이름은 영어나 별명인 경우가 많은데, 현장에서는 이 이름으로 예매를 찾는다.
 */
export function AdditionalInfo() {
  const router = useRouter();
  const [result, setResult] = useState<OAuthLoginResult>();

  useEffect(() => {
    getOAuthResult().then(
      (loaded) => (loaded.pendingSignUp ? setResult(loaded) : router.replace("/login")),
      () => router.replace("/login?oauthFailed"),
    );
  }, [router]);

  return result?.pendingSignUp ? <AdditionalInfoForm result={result} pendingSignUp={result.pendingSignUp} /> : null;
}

function AdditionalInfoForm({ result, pendingSignUp }: { result: OAuthLoginResult; pendingSignUp: PendingSignUp }) {
  const [consents, setConsents] = useState(NO_CONSENTS);
  const [filled, setFilled] = useState(false);
  const [mailSentTo, setMailSentTo] = useState<string>();
  const asksEmail = pendingSignUp.emailRequired;
  const requiredFields = ["name", "birthDate", "phoneNumber", ...(asksEmail ? ["email"] : [])];

  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (values: FormData) => {
      const signedUp = await signUpWithOAuth({
        name: textOf(values, "name"),
        birthDate: toIsoDate(textOf(values, "birthDate")),
        phoneNumber: textOf(values, "phoneNumber"),
        email: asksEmail ? textOf(values, "email") : undefined,
        ...consents,
      });
      if (signedUp.loggedIn) {
        await leaveTo(signedUp.returnPath);
      }
      setMailSentTo(signedUp.email);
    },
    { fieldOfCode: FIELD_OF_SIGN_UP_ERROR },
  );

  if (mailSentTo) {
    return <VerificationMailSent kind="audience" email={mailSentTo} loginHref={withReturnPath(LOGIN_PAGE.audience, result.returnPath)} />;
  }
  return (
    <Form
      onSubmit={submit}
      onValuesChange={(values) => setFilled(areAllFilled(values, requiredFields) && digitsOf(textOf(values, "birthDate")).length === 8)}
      fieldErrors={fieldErrors}
      className="flex flex-1 flex-col gap-md"
    >
      <Banner title="조금만 더 적어 주세요">
        {receivedText(result, pendingSignUp)}연령 확인과 현장 검색, 공연 안내에 필요합니다.
      </Banner>
      <TextField
        label="이름"
        name="name"
        autoComplete="name"
        defaultValue={pendingSignUp.name ?? undefined}
        helper="현장에서 폰이 꺼졌을 때 이름으로 찾습니다"
        error={fieldErrors.name}
      />
      <BirthDateField error={fieldErrors.birthDate} />
      <PhoneNumberField helper="본인 번호를 적어 주세요. 공연 변경 안내를 문자로 보냅니다" error={fieldErrors.phoneNumber} />
      {asksEmail && (
        <TextField
          label="이메일"
          name="email"
          type="email"
          autoComplete="email"
          defaultValue={pendingSignUp.email ?? undefined}
          helper="가입하면 인증 메일을 보냅니다 · 24시간 안에 눌러 주세요"
          error={fieldErrors.email}
        />
      )}
      <ConsentFields consents={consents} onChange={setConsents} />
      <BottomAction>
        <FormError error={formError} />
        <Button type="submit" fullWidth pending={pending} disabled={!filled || !areRequiredConsentsAgreed(consents)}>
          시작하기
        </Button>
      </BottomAction>
    </Form>
  );
}

function receivedText({ provider }: OAuthLoginResult, { name, emailRequired }: PendingSignUp): string {
  const received = [name && "이름", !emailRequired && "이메일"].filter(Boolean).join("과 ");
  return provider && received ? `${PROVIDER_NAMES[provider]}에서 ${received}을 받았습니다. ` : "";
}
