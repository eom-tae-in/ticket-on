"use client";

import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { CHECKIN_ENTRANCE_PAGE } from "@/shared/navigation/checkinPages";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { logInCheckin } from "./checkinApi";

/** 검표 로그인 — 행사마다 하나인 검표 계정으로 들어간다 */
export function CheckinLogin() {
  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    await logInCheckin({ loginId: textOf(values, "loginId"), password: textOf(values, "password") });
    await leaveTo(CHECKIN_ENTRANCE_PAGE);
  });

  return (
    <main className="flex min-h-dvh flex-col bg-bg-surface">
      <div className="mx-auto flex w-full max-w-[480px] flex-1 flex-col gap-md px-lg pt-3xl pb-xl">
        <div className="flex flex-col gap-sm">
          <h1 className="flex items-center gap-xs text-display-medium text-text-primary">
            <span>
              ticket-<span className="text-text-brand">on</span>
            </span>
            <Badge tone="brand">검표</Badge>
          </h1>
          <p className="text-body-medium text-text-secondary">운영진에게 받은 이 행사의 검표 계정으로 들어갑니다.</p>
        </div>
        <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-1 flex-col gap-md">
          <TextField
            label="검표 아이디"
            name="loginId"
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            placeholder="gate-000000"
            error={fieldErrors.loginId}
          />
          <TextField label="비밀번호" name="password" type="password" autoComplete="current-password" error={fieldErrors.password} />
          <p className="text-caption text-text-secondary">
            비밀번호를 잊었으면 운영진에게 재발급을 요청하세요. 재발급하면 로그인된 기기가 모두 끊깁니다.
          </p>
          <BottomAction>
            <FormError error={formError} />
            <Button type="submit" fullWidth pending={pending}>
              로그인
            </Button>
          </BottomAction>
        </Form>
      </div>
    </main>
  );
}
