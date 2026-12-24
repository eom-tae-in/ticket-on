"use client";

import { CircleCheck, KeyRound } from "lucide-react";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { Form } from "@/shared/ui/Form";
import { TextField } from "@/shared/ui/TextField";
import { resetPassword, type EmailAccountKind } from "./accountApi";
import { FORGOT_PASSWORD_PAGE, LOGIN_PAGE, withReturnPath } from "./accountPages";
import { textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";

const PASSWORDS_DIFFER_MESSAGE = "위에 적은 비밀번호와 다릅니다.";

type ResetPasswordFormProps = {
  kind: EmailAccountKind;
  token: string;
  /** 비밀번호를 찾기 전에 보던 화면. 로그인하면 여기로 돌아간다 */
  returnPath?: string;
};

/** 새 비밀번호 정하기 — 비밀번호 찾기 메일의 링크로 연다 */
export function ResetPasswordForm({ kind, token, returnPath }: ResetPasswordFormProps) {
  const [changed, setChanged] = useState(false);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    const newPassword = textOf(values, "newPassword");
    if (newPassword !== textOf(values, "newPasswordAgain")) {
      throw new ApiError(PASSWORDS_DIFFER_MESSAGE, 0, "", { newPasswordAgain: PASSWORDS_DIFFER_MESSAGE });
    }
    await resetPassword(kind, { token, newPassword });
    setChanged(true);
  });

  if (changed) {
    return (
      <div className="my-auto">
        <EmptyState
          icon={CircleCheck}
          title="비밀번호를 바꿨습니다"
          description="새 비밀번호로 로그인해 주세요."
          action={
            <ButtonLink variant="secondary" size="medium" href={withReturnPath(LOGIN_PAGE[kind], returnPath)}>
              로그인
            </ButtonLink>
          }
        />
      </div>
    );
  }
  const linkError = formError?.code.startsWith("PASSWORD_RESET_LINK_") ? formError.message : fieldErrors.token;
  if (!token || linkError) {
    return (
      <div className="my-auto">
        <EmptyState
          icon={KeyRound}
          title="이 링크로는 바꿀 수 없습니다"
          description={linkError ?? "메일에 있는 링크를 끝까지 눌러 열어 주세요."}
          action={
            <ButtonLink variant="secondary" size="medium" href={withReturnPath(FORGOT_PASSWORD_PAGE[kind], returnPath)}>
              비밀번호 찾기
            </ButtonLink>
          }
        />
      </div>
    );
  }
  return (
    <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-1 flex-col gap-md">
      <h2 className="text-heading-small text-text-primary">새 비밀번호를 정해 주세요</h2>
      <TextField
        label="새 비밀번호"
        name="newPassword"
        type="password"
        autoComplete="new-password"
        helper="8자 이상"
        error={fieldErrors.newPassword}
      />
      <TextField
        label="한 번 더 입력"
        name="newPasswordAgain"
        type="password"
        autoComplete="new-password"
        error={fieldErrors.newPasswordAgain}
      />
      <p className="text-caption text-text-tertiary">바꾸면 로그인된 다른 기기는 모두 로그아웃됩니다.</p>
      <BottomAction>
        <FormError error={formError} />
        <Button type="submit" fullWidth pending={pending}>
          비밀번호 바꾸기
        </Button>
      </BottomAction>
    </Form>
  );
}
