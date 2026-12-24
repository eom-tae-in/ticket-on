"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ChevronDown, DoorOpen, IdCard } from "lucide-react";
import { formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { useAction } from "@/shared/lib/useAction";
import { CHECKIN_ENTRANCE_PAGE } from "@/shared/navigation/checkinPages";
import { Menu } from "@/shared/ui/Menu";
import { CHECKIN_DESK_KEY, chooseEntrance, type CheckinDesk } from "./checkinApi";

/** 8/29 (토) · 2일차. 하루짜리 행사면 날짜만 */
function sessionText(session: CheckinDesk["session"]): string {
  if (!session) {
    return "";
  }
  return [formatMonthDayWeekday(session.date), session.startTime, session.dayCount > 1 && `${session.dayNumber}일차`].filter(Boolean).join(" · ");
}

/** Figma Check-in Header — 행사와 날짜, 이 기기의 입구. 입장 누계는 띄우지 않는다(docs/10) */
export function CheckinHeader({ desk }: { desk: CheckinDesk }) {
  const queryClient = useQueryClient();
  const change = useAction(async (entranceId: number) => {
    queryClient.setQueryData(CHECKIN_DESK_KEY, await chooseEntrance(entranceId));
  });
  const selected = desk.entrances.find(({ entranceId }) => entranceId === desk.selectedEntranceId);

  return (
    <>
      <header className="flex shrink-0 items-center gap-sm bg-bg-canvas py-xs ps-lg pe-md md:bg-bg-surface md:px-2xl">
        <div className="min-w-0 flex-1">
          <h1 className="truncate text-label-medium text-text-primary">{desk.eventTitle}</h1>
          <p className="text-caption text-text-secondary">{sessionText(desk.session)}</p>
        </div>
        <Menu
          label="입구 바꾸기"
          align="end"
          items={[
            ...desk.entrances.map(({ entranceId, name }) => ({
              label: name,
              current: entranceId === desk.selectedEntranceId,
              onSelect: () => change.run(entranceId),
            })),
            { label: "소리와 기기 설정", href: CHECKIN_ENTRANCE_PAGE },
          ]}
          trigger={(button) => (
            <button
              {...button}
              type="button"
              aria-label={`입구 바꾸기, 지금 ${selected?.name}`}
              className="flex min-h-control-md max-w-[45vw] items-center gap-2xs rounded-md bg-bg-neutral px-md text-label-medium text-text-primary"
            >
              <DoorOpen aria-hidden className="size-icon-md shrink-0" />
              <span className="truncate">{selected?.name}</span>
              <ChevronDown aria-hidden className="size-icon-md shrink-0" />
            </button>
          )}
        />
      </header>
      {desk.idCheckRequired && (
        <p className="flex shrink-0 items-center justify-center gap-xs bg-bg-warning px-lg py-xs text-label-medium text-text-on-warning">
          <IdCard aria-hidden className="size-icon-md" />
          신분증 확인
        </p>
      )}
    </>
  );
}
