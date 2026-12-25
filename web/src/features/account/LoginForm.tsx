"use client";

import { ChevronRight } from "lucide-react";
import { useState } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { TextField } from "@/shared/ui/TextField";
import { logIn, type PasswordAccountKind } from "./accountApi";
import { FORGOT_PASSWORD_PAGE, LOGIN_PAGE, SIGN_UP_PAGE, withReturnPath } from "./accountPages";
import { textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";
import { OAuthFailure } from "./OAuthFailure";
import { OAuthLogin } from "./OAuthLogin";
import { ResendVerificationMail } from "./ResendVerificationMail";

const DESCRIPTIONS: Record<PasswordAccountKind, string> = {
  audience: "로그인하고 예매를 이어 가세요",
  staff: "행사를 만들고 운영하는 주최자 로그인입니다",
  admin: "관리자 로그인입니다",
};

/** 비밀번호까지 맞았는데 이메일 인증만 남았다는 서버의 오류 코드 */
const EMAIL_NOT_VERIFIED_CODES = ["AUDIENCE_LOGIN_EMAIL_NOT_VERIFIED", "STAFF_LOGIN_EMAIL_NOT_VERIFIED"];

type LoginFormProps = {
  kind: PasswordAccountKind;
  /** 로그인하면 돌아갈 경로. 같은 사이트 안의 경로인지는 서버가 본다 */
  returnPath?: string;
  /** 카카오·구글 로그인이 실패해 돌아왔다 */
  oauthFailed?: boolean;
};

/** 로그인 — 관객, 주최자, 관리자가 같은 틀을 쓴다 */
export function LoginForm({ kind, returnPath, oauthFailed = false }: LoginFormProps) {
  const [email, setEmail] = useState("");

  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    setEmail(textOf(values, "email"));
    const nextPath = await logIn(kind, {
      email: textOf(values, "email"),
      password: textOf(values, "password"),
      returnPath,
    });
    await leaveTo(nextPath);
  });

  // 주최자와 관리자 로그인은 위쪽 막대에 화면 제목이 따로 있다
  const Logo = kind === "audience" ? "h1" : "p";
  return (
    <div className="flex flex-col gap-md">
      <div className="flex flex-col gap-xs py-xs">
        <Logo className="text-display-medium text-text-primary">
          ticket-<span className="text-text-brand">on</span>
        </Logo>
        <p className="text-body-medium text-text-secondary">{DESCRIPTIONS[kind]}</p>
      </div>

      {returnPath && (
        <Banner tone="neutral" title="보던 화면으로 돌아갑니다">
          로그인하면 보던 화면으로 바로 이어집니다.
        </Banner>
      )}
      {oauthFailed && !formError && <OAuthFailure />}

      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        <TextField label="이메일" name="email" type="email" autoComplete="username" error={fieldErrors.email} />
        <TextField label="비밀번호" name="password" type="password" autoComplete="current-password" error={fieldErrors.password} />
        <FormError error={formError} />
        {kind !== "admin" && formError && EMAIL_NOT_VERIFIED_CODES.includes(formError.code) && (
          <ResendVerificationMail kind={kind} email={email} returnPath={returnPath} />
        )}
        <Button type="submit" fullWidth pending={pending}>
          로그인
        </Button>
      </Form>

      {kind !== "admin" && (
        <nav aria-label="계정" className="flex items-center justify-center gap-xs">
          <ButtonLink variant="tertiary" size="medium" href={withReturnPath(FORGOT_PASSWORD_PAGE[kind], returnPath)}>
            비밀번호 찾기
          </ButtonLink>
          <span aria-hidden className="text-text-tertiary">
            ·
          </span>
          <ButtonLink variant="tertiary" size="medium" href={withReturnPath(SIGN_UP_PAGE[kind], returnPath)}>
            회원가입
          </ButtonLink>
        </nav>
      )}
      {kind === "audience" && <OAuthLogin returnPath={returnPath} />}
      {kind !== "admin" && (
        <div className="flex justify-center pt-md">
          <ButtonLink
            variant="tertiary"
            size="medium"
            href={kind === "audience" ? LOGIN_PAGE.staff : LOGIN_PAGE.audience}
            trailingIcon={<ChevronRight aria-hidden className="size-icon-md text-icon-primary" />}
          >
            {kind === "audience" ? "주최자 로그인" : "관객 로그인"}
          </ButtonLink>
        </div>
      )}
    </div>
  );
}
