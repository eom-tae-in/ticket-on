"use client";

import { useState } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { resendVerificationMail, type EmailAccountKind } from "./accountApi";

/** 인증 메일 다시 보내기 — 가입을 마친 화면과, 인증하지 않은 계정으로 로그인하려 할 때 보인다(docs/01) */
export function ResendVerificationMail({ kind, email, returnPath }: { kind: EmailAccountKind; email: string; returnPath?: string }) {
  const [sent, setSent] = useState(false);
  const { submit, pending, fieldErrors, formError } = useSubmit(async () => {
    setSent(false);
    await resendVerificationMail(kind, { email, returnPath });
    setSent(true);
  });
  const error = fieldErrors.email ?? formError?.message;

  return (
    <div className="flex flex-col items-center gap-xs">
      <Button variant="secondary" size="medium" pending={pending} onClick={() => submit()}>
        인증 메일 다시 받기
      </Button>
      <p role="status" className={error ? "text-caption text-text-danger" : "text-caption text-text-secondary"}>
        {error ?? (sent && "메일을 다시 보냈습니다. 앞에 받은 링크는 열리지 않으니 새 메일의 링크를 눌러 주세요.")}
      </p>
    </div>
  );
}
