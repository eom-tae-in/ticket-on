"use client";

import { useRef } from "react";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Button } from "@/shared/ui/Button";
import { TextField } from "@/shared/ui/TextField";
import { getRandomNickname } from "./myProfileApi";

type NicknameFieldProps = { defaultValue?: string; size?: "large" | "medium"; error?: string };

/** 운영진 닉네임 칸 — [랜덤 생성]을 누르면 아무도 쓰지 않는 닉네임으로 채운다 */
export function NicknameField({ defaultValue, size, error }: NicknameFieldProps) {
  const ref = useRef<HTMLInputElement>(null);
  const random = useSubmit(async () => {
    const nickname = await getRandomNickname();
    if (ref.current) {
      ref.current.value = nickname;
      // 직접 적은 것과 같게 알려 보내기 버튼이 켜지게 한다
      ref.current.dispatchEvent(new Event("input", { bubbles: true }));
    }
  });

  return (
    <TextField
      ref={ref}
      size={size}
      label="닉네임"
      name="nickname"
      autoComplete="off"
      defaultValue={defaultValue}
      helper="운영진 프로필에 이름 대신 보입니다 · 20자 이하"
      error={error ?? random.formError?.message}
      beside={
        <Button variant="secondary" size={size} pending={random.pending} onClick={() => random.submit()}>
          랜덤 생성
        </Button>
      }
    />
  );
}
