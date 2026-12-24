"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarClock } from "lucide-react";
import type { ComponentProps, ReactNode } from "react";
import { eventPartKey, getEventWizard, getSchedule, type EventPath } from "@/shared/event/organizerEventApi";
import { EventConsoleHeader } from "@/shared/layout/EventConsoleHeader";
import { QueryView } from "@/shared/layout/QueryView";
import { eventsPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";

type EventConsoleFrameProps = Pick<ComponentProps<typeof EventConsoleHeader>, "tab" | "note" | "action"> & {
  event: EventPath;
  children: ReactNode;
};

/** 판매를 시작한 행사의 화면 틀 — 행사를 불러와 머리와 탭을 붙인다 */
export function EventConsoleFrame({ event: path, children, ...header }: EventConsoleFrameProps) {
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });

  return (
    <QueryView query={event}>
      {(loadedEvent) =>
        loadedEvent.status === "DRAFT" ? (
          <EmptyState
            icon={CalendarClock}
            title="판매를 시작한 뒤부터 볼 수 있습니다"
            description="아직 작성 중인 행사입니다."
            action={
              <ButtonLink href={eventsPage(path.organizerId)} variant="secondary" size="medium">
                내 행사로 가기
              </ButtonLink>
            }
          />
        ) : (
          <QueryView query={schedule}>
            {(loadedSchedule) => (
              <>
                <EventConsoleHeader organizerId={path.organizerId} event={loadedEvent} schedule={loadedSchedule} {...header} />
                {children}
              </>
            )}
          </QueryView>
        )
      }
    </QueryView>
  );
}
