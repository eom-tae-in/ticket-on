"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { BottomAction, NarrowPage } from "@/shared/layout/NarrowPage";
import { textOf } from "@/shared/lib/fieldValues";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { unlockEvent } from "./eventApi";

/** 암호 보호 행사 — 암호를 맞히면 그 자리에서 행사가 열린다 */
export function EventPasswordForm({ publicAddress, message }: { publicAddress: string; message: string }) {
  const router = useRouter();
  const [filled, setFilled] = useState(false);
  const [opened, setOpened] = useState(false);
  const { submit, pending, fieldErrors, formError } = useSubmit(
    async (password: string) => {
      await unlockEvent(publicAddress, password);
      setOpened(true);
      router.refresh();
    },
    { fieldOfCode: { EVENT_PASSWORD_MISMATCH: "password" } },
  );

  return (
    <NarrowPage title="행사 상세" backHref="/">
      <Form
        className="flex flex-1 flex-col gap-lg"
        fieldErrors={fieldErrors}
        onValuesChange={(values) => setFilled(textOf(values, "password") !== "")}
        onSubmit={(values) => submit(textOf(values, "password"))}
      >
        <h2 className="text-heading-small text-text-primary">{message}</h2>
        <TextField
          label="암호"
          name="password"
          type="password"
          autoComplete="off"
          helper="주최자에게 받은 암호를 입력해 주세요."
          error={fieldErrors.password}
        />
        <BottomAction>
          <FormError error={formError} />
          <Button type="submit" fullWidth disabled={!filled} pending={pending || opened}>
            확인
          </Button>
        </BottomAction>
      </Form>
    </NarrowPage>
  );
}
