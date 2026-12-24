"use client";

import { useState } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { BottomAction } from "@/shared/layout/NarrowPage";
import { NicknameField } from "@/shared/organizer/NicknameField";
import { Button } from "@/shared/ui/Button";
import { Form } from "@/shared/ui/Form";
import { TextField } from "@/shared/ui/TextField";
import { signUpStaff } from "./accountApi";
import { areAllFilled, textOf } from "@/shared/lib/fieldValues";
import { FormError } from "@/shared/ui/FormError";
import { FIELD_OF_SIGN_UP_ERROR } from "./signUpErrors";
import { VerificationMailSent } from "./VerificationMailSent";

const REQUIRED_FIELDS = ["name", "nickname", "email", "password"];

/** 주최자 회원가입 — 단체가 아니라 사람의 로그인을 만든다. 주최자(단체) 신청은 로그인한 뒤에 한다(docs/01) */
export function StaffSignUpForm({ returnPath }: { returnPath?: string }) {
  const [filled, setFilled] = useState(false);
  const [signedUpEmail, setSignedUpEmail] = useState<string>();

  const signUp = useSubmit(
    async (values: FormData) => {
      const email = textOf(values, "email");
      await signUpStaff({
        name: textOf(values, "name"),
        nickname: textOf(values, "nickname"),
        email,
        password: textOf(values, "password"),
        returnPath,
      });
      setSignedUpEmail(email);
    },
    { fieldOfCode: FIELD_OF_SIGN_UP_ERROR },
  );

  if (signedUpEmail) {
    return <VerificationMailSent kind="staff" email={signedUpEmail} returnPath={returnPath} />;
  }
  return (
    <Form
      onSubmit={signUp.submit}
      onValuesChange={(values) => setFilled(areAllFilled(values, REQUIRED_FIELDS))}
      fieldErrors={signUp.fieldErrors}
      className="flex flex-1 flex-col gap-md"
    >
      <p className="text-body-medium text-text-secondary">
        행사를 만들고 운영하는 로그인입니다. 관객 계정이 있어도 따로 만들고, 같은 이메일을 써도 됩니다.
      </p>
      <TextField
        label="이름"
        name="name"
        autoComplete="name"
        helper="공개 페이지에는 나오지 않습니다"
        error={signUp.fieldErrors.name}
      />
      <NicknameField error={signUp.fieldErrors.nickname} />
      <TextField
        label="이메일"
        name="email"
        type="email"
        autoComplete="email"
        helper="가입하면 인증 메일을 보냅니다 · 24시간 안에 눌러 주세요"
        error={signUp.fieldErrors.email}
      />
      <TextField
        label="비밀번호"
        name="password"
        type="password"
        autoComplete="new-password"
        placeholder="8자 이상"
        error={signUp.fieldErrors.password}
      />
      <BottomAction>
        <FormError error={signUp.formError} />
        <Button type="submit" fullWidth pending={signUp.pending} disabled={!filled}>
          가입하기
        </Button>
      </BottomAction>
    </Form>
  );
}
