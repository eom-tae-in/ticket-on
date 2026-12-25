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
        {error ?? (sent && "메일을 보냈습니다. 여러 통을 받았다면 가장 나중에 온 메일의 링크를 눌러 주세요. 메일은 1분에 한 번만 보냅니다.")}
      </p>
    </div>
  );
}
