import { Mail } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import type { EmailAccountKind } from "./accountApi";
import { LOGIN_PAGE, withReturnPath } from "./accountPages";
import { ResendVerificationMail } from "./ResendVerificationMail";

/** 가입을 마친 화면 — 메일의 링크를 눌러야 로그인할 수 있다 */
export function VerificationMailSent({ kind, email, returnPath }: { kind: EmailAccountKind; email: string; returnPath?: string }) {
  return (
    <div className="my-auto">
      <EmptyState
        icon={Mail}
        title="인증 메일을 보냈습니다"
        description={
          <>
            <strong className="text-label-medium text-text-primary">{email}</strong>
            <br />
            메일의 링크를 24시간 안에 누르면 가입이 끝납니다. 메일이 보이지 않으면 스팸함도 확인해 주세요.
          </>
        }
        action={
          <>
            <ResendVerificationMail kind={kind} email={email} returnPath={returnPath} />
            <ButtonLink variant="tertiary" size="medium" href={withReturnPath(LOGIN_PAGE[kind], returnPath)}>
              로그인
            </ButtonLink>
          </>
        }
      />
    </div>
  );
}
