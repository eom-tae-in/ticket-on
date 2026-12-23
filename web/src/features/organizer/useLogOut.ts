"use client";

import { useAction } from "@/shared/lib/useAction";
import { leaveTo } from "@/shared/navigation/leaveTo";
import { logOut } from "./organizerApi";

/** 주최자 쪽 로그인만 끊는다. 같은 브라우저의 관객 로그인은 그대로다(docs/01 "같은 이메일로 양쪽 가입") */
export function useLogOut() {
  return useAction(async () => {
    await logOut();
    await leaveTo("/organizer/login");
  });
}
