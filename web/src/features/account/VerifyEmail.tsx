"use client";

import { CircleCheck, LoaderCircle, MailWarning } from "lucide-react";
import { useEffect, useState } from "react";
import { ApiError, SERVER_FAILED_MESSAGE } from "@/shared/api/ApiError";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { verifyEmail, type EmailAccountKind } from "./accountApi";
import { LOGIN_PAGE, SIGN_UP_PAGE, withReturnPath } from "./accountPages";

type State = { step: "verifying" } | { step: "verified" } | { step: "failed"; message: string; code: string; canRetry: boolean };

const DONE_DESCRIPTIONS: Record<EmailAccountKind, string> = {
  audience: "이제 예매할 수 있습니다.",
  staff: "이제 주최자로 로그인할 수 있습니다.",
};

type VerifyEmailProps = {
  kind: EmailAccountKind;
  token: string;
  /** 가입하기 전에 보던 화면. 로그인하면 여기로 돌아간다 */
  returnPath?: string;
};

/** 인증 메일의 링크를 연 화면. 열리자마자 인증하고 결과를 보인다 */
export function VerifyEmail({ kind, token, returnPath }: VerifyEmailProps) {
  const [state, setState] = useState<State>({ step: "verifying" });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    verifyOnce(kind, token, attempt).then(
      () => active && setState({ step: "verified" }),
      (error: unknown) => {
        const { message, code, status } = error instanceof ApiError ? error : { message: SERVER_FAILED_MESSAGE, code: "", status: 0 };
        if (active) {
          setState({ step: "failed", message, code, canRetry: status === 0 || status >= 500 });
        }
      },
    );
    return () => {
      active = false;
    };
  }, [kind, token, attempt]);

  if (state.step === "verifying") {
    return (
      <p role="status" className="m-auto flex items-center gap-xs text-body-medium text-text-secondary">
        <LoaderCircle aria-hidden className="size-icon-md animate-spin motion-reduce:animate-none" />
        이메일을 확인하고 있습니다
      </p>
    );
  }

  const loginLink = (
    <ButtonLink variant="secondary" size="medium" href={withReturnPath(LOGIN_PAGE[kind], returnPath)}>
      로그인
    </ButtonLink>
  );
  if (state.step === "verified" || state.code === "EMAIL_ALREADY_VERIFIED") {
    return (
      <div className="my-auto">
        <EmptyState icon={CircleCheck} title="이메일 인증이 끝났습니다" description={DONE_DESCRIPTIONS[kind]} action={loginLink} />
      </div>
    );
  }
  return (
    <div className="my-auto">
      <EmptyState
        icon={MailWarning}
        title="이메일을 인증하지 못했습니다"
        description={state.message}
        action={
          state.canRetry ? (
            <Button
              variant="secondary"
              size="medium"
              onClick={() => {
                setState({ step: "verifying" });
                setAttempt(attempt + 1);
              }}
            >
              다시 시도
            </Button>
          ) : (
            <>
              {/* 인증 메일은 로그인 화면에서 다시 받는다. 비밀번호까지 맞아야 그 버튼이 보인다 */}
              {loginLink}
              <ButtonLink variant="tertiary" size="medium" href={withReturnPath(SIGN_UP_PAGE[kind], returnPath)}>
                회원가입
              </ButtonLink>
            </>
          )
        }
      />
    </div>
  );
}

/** 같은 링크를 두 번 보내지 않는다. 개발 중에는 React가 화면을 두 번 준비해 이미 인증했다는 답이 온다 */
const verifications = new Map<string, Promise<void>>();

function verifyOnce(kind: EmailAccountKind, token: string, attempt: number): Promise<void> {
  const key = `${kind}:${token}:${attempt}`;
  const verification = verifications.get(key) ?? verifyEmail(kind, token);
  verifications.set(key, verification);
  return verification;
}
