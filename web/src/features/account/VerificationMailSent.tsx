import { Mail } from "lucide-react";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import type { EmailAccountKind } from "./accountApi";
import { ResendVerificationMail } from "./ResendVerificationMail";

/** 가입을 마친 화면 — 메일의 링크를 눌러야 로그인할 수 있다 */
export function VerificationMailSent({ kind, email, loginHref }: { kind: EmailAccountKind; email: string; loginHref: string }) {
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
            <ResendVerificationMail kind={kind} email={email} />
            <ButtonLink variant="tertiary" size="medium" href={loginHref}>
              로그인
            </ButtonLink>
          </>
        }
      />
    </div>
  );
}
