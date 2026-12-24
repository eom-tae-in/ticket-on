"use client";

import { useQuery } from "@tanstack/react-query";
import Link from "next/link";
import type { ReactNode } from "react";
import { MY_PROFILE_PAGE } from "@/shared/navigation/organizerPages";
import { Badge } from "@/shared/ui/Badge";
import { Button } from "@/shared/ui/Button";
import { getMyProfile, MY_PROFILE_KEY } from "./organizerApi";
import { useLogOut } from "./useLogOut";

/** 아직 주최자를 고르기 전의 화면 틀 — 소속 없음, 신청서, 심사 중. 왼쪽 메뉴가 없다 */
export function EntryPage({ children }: { children: ReactNode }) {
  const profile = useQuery({ queryKey: MY_PROFILE_KEY, queryFn: getMyProfile });
  const logOut = useLogOut();

  return (
    <div className="flex min-h-dvh flex-col bg-bg-canvas">
      <header className="flex items-center gap-md border-b border-border-subtle bg-bg-surface px-md py-md md:px-2xl">
        <Logo />
        <Badge>주최 관리</Badge>
        <Link href={MY_PROFILE_PAGE} className="ms-auto min-w-0 truncate text-label-medium text-text-secondary hover:underline">
          {profile.data?.nickname}
        </Link>
        <Button variant="tertiary" size="medium" pending={logOut.pending} onClick={() => logOut.run()}>
          로그아웃
        </Button>
      </header>
      <main className="flex flex-1 justify-center px-md py-3xl md:px-2xl md:py-5xl">
        <div className="flex w-full max-w-[640px] flex-col gap-xl">{children}</div>
      </main>
    </div>
  );
}

export function EntryTitle({ title, children }: { title: string; children: ReactNode }) {
  return (
    <div className="flex flex-col gap-2xs">
      <h1 className="text-heading-xl text-text-primary">{title}</h1>
      <p className="text-body-medium text-text-secondary">{children}</p>
    </div>
  );
}

/** 글자로 쓴 로고 */
function Logo() {
  return (
    <p className="text-heading-large text-text-primary">
      ticket-<span className="text-text-brand">on</span>
    </p>
  );
}
