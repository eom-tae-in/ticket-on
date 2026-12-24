"use client";

import { useQuery } from "@tanstack/react-query";
import { CircleAlert, LockKeyhole } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect, type ReactNode } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { Loading, QueryView } from "@/shared/layout/QueryView";
import { CHECKIN_ENTRANCE_PAGE } from "@/shared/navigation/checkinPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { CHECKIN_DESK_KEY, getDesk, type CheckinDesk } from "./checkinApi";

/** 회차가 바뀌거나 운영진이 입구를 고친 것을 이만큼마다 알아차린다 */
const REFRESH_MILLISECONDS = 60_000;

/** 검표할 행사를 불러와 그린다. 검표가 닫혔거나 운영진이 행사를 고르지 않았으면 그 까닭을 보인다 */
export function DeskView({ children }: { children: (desk: CheckinDesk) => ReactNode }) {
  const desk = useQuery({ queryKey: CHECKIN_DESK_KEY, queryFn: getDesk, refetchInterval: REFRESH_MILLISECONDS });
  const code = desk.error instanceof ApiError ? desk.error.code : undefined;

  if (code === "CHECKIN_CLOSED" || code === "CHECKIN_EVENT_NOT_CHOSEN") {
    return (
      <main className="flex min-h-dvh items-center justify-center bg-bg-surface">
        {code === "CHECKIN_CLOSED" ? (
          <EmptyState icon={LockKeyhole} title={desk.error?.message ?? ""} description="입장 현황은 운영진이 주최 화면에서 볼 수 있습니다." />
        ) : (
          <EmptyState
            icon={CircleAlert}
            title={desk.error?.message ?? ""}
            description="주최 화면의 행사에서 [검표 화면 열기]를 눌러 주세요."
            action={
              <ButtonLink href="/organizer" variant="secondary" size="medium">
                주최 화면으로 가기
              </ButtonLink>
            }
          />
        )}
      </main>
    );
  }
  return <QueryView query={desk}>{children}</QueryView>;
}

/** 입구까지 고른 기기에서만 그린다. 고르지 않았거나 운영진이 그 입구를 지웠으면 입구 선택으로 보낸다 */
export function EntranceChosen({ children }: { children: (desk: CheckinDesk) => ReactNode }) {
  return <DeskView>{(desk) => (desk.selectedEntranceId === undefined ? <GoToEntrance /> : children(desk))}</DeskView>;
}

function GoToEntrance() {
  const router = useRouter();
  useEffect(() => router.replace(CHECKIN_ENTRANCE_PAGE), [router]);
  return <Loading />;
}
