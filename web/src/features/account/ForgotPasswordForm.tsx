"use client";

import { Mail } from "lucide-react";
import { useState } from "react";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Form } from "@/shared/ui/Form";
import { RadioField } from "@/shared/ui/RadioField";
import { TextField } from "@/shared/ui/TextField";
import { requestPasswordReset, type EmailAccountKind } from "./accountApi";
import { LOGIN_PAGE, withReturnPath } from "./accountPages";
import { textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";

type ForgotPasswordFormProps = {
  initialKind: EmailAccountKind;
  /** 로그인하려던 화면. 새 비밀번호로 로그인하면 여기로 돌아간다 */
  returnPath?: string;
};

/** 비밀번호 찾기. 같은 이메일로 두 계정이 있을 수 있어 어느 쪽인지 묻고, 가입 여부와 상관없이 같은 안내를 보인다(docs/01) */
export function ForgotPasswordForm({ initialKind, returnPath }: ForgotPasswordFormProps) {
  const [sentTo, setSentTo] = useState<{ kind: EmailAccountKind; email: string }>();
  // 보던 화면은 그 계정으로만 볼 수 있다. 다른 계정으로 바꿔 골랐으면 그 계정의 홈으로 간다
  const returnPathOf = (kind: EmailAccountKind) => (kind === initialKind ? returnPath : undefined);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    const kind: EmailAccountKind = textOf(values, "account") === "staff" ? "staff" : "audience";
    const email = textOf(values, "email");
    await requestPasswordReset(kind, { email, returnPath: returnPathOf(kind) });
    setSentTo({ kind, email });
  });

  if (sentTo) {
    return (
      <div className="my-auto">
        <EmptyState
          icon={Mail}
          title="입력한 이메일로 안내를 보냈습니다"
          description={
            <>
              <strong className="text-label-medium text-text-primary">{sentTo.email}</strong>
              <br />
              메일의 링크는 1시간 동안 열립니다. 메일이 오지 않으면 고른 계정과 이메일이 맞는지 확인해 주세요. 메일은 1분에 한 번만 보냅니다.
            </>
          }
          action={
            <>
              <ButtonLink variant="secondary" size="medium" href={withReturnPath(LOGIN_PAGE[sentTo.kind], returnPathOf(sentTo.kind))}>
                로그인
              </ButtonLink>
              <Button variant="tertiary" size="medium" onClick={() => setSentTo(undefined)}>
                다시 입력하기
              </Button>
            </>
          }
        />
      </div>
    );
  }
  return (
    <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-1 flex-col gap-md">
      <fieldset>
        <legend className="mb-md text-heading-small text-text-primary">어느 계정의 비밀번호인가요?</legend>
        <div className="flex flex-col gap-2xs">
          <RadioField
            name="account"
            value="audience"
            defaultChecked={initialKind === "audience"}
            label="관객 계정"
            description="예매·내 티켓에 쓰는 계정"
          />
          <RadioField
            name="account"
            value="staff"
            defaultChecked={initialKind === "staff"}
            label="주최자 로그인"
            description="행사를 만들고 운영하는 계정"
          />
        </div>
      </fieldset>
      <TextField label="이메일" name="email" type="email" autoComplete="username" error={fieldErrors.email} />
      <p className="text-caption text-text-tertiary">
        입력한 이메일로 재설정 링크를 보냅니다. 링크는 1시간 동안 열립니다. 가입된 이메일이 아니어도 같은 안내가 나옵니다.
      </p>
      <BottomAction>
        <FormError error={formError} />
        <Button type="submit" fullWidth pending={pending}>
          재설정 메일 받기
        </Button>
      </BottomAction>
    </Form>
  );
}
