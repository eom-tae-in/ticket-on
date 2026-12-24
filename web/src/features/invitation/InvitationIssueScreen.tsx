"use client";

import { useQuery } from "@tanstack/react-query";
import { CalendarX2 } from "lucide-react";
import { useState } from "react";
import {
  eventPartKey,
  getEventWizard,
  getFloorPlan,
  getSchedule,
  getStaffSeats,
  type EventPath,
} from "@/shared/event/organizerEventApi";
import { EventBreadcrumb } from "@/shared/layout/EventConsoleHeader";
import { QueryView } from "@/shared/layout/QueryView";
import { invitationsPage } from "@/shared/navigation/organizerPages";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { InvitationIssueForm, type SessionOption } from "./InvitationIssueForm";

/** 초대권 발권 — 회차와 방식, 받는 사람, 자리를 정한다 */
export function InvitationIssueScreen({ organizerId, eventId }: { organizerId: string; eventId: string }) {
  const path = { organizerId: Number(organizerId), eventId: Number(eventId) };
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });

  return (
    <QueryView query={event}>
      {({ status, basicInformation: { title } }) => (
        <>
          <PageHeader
            breadcrumb={
              <EventBreadcrumb
                organizerId={path.organizerId}
                trail={[{ label: title }, { label: "관계자석 · 초대권", href: invitationsPage(organizerId, eventId) }]}
              />
            }
            title="초대권 발권"
            description="받는 사람마다 따로 보낼지(개별), 한 사람에게 몰아줄지(단체) 고릅니다."
          />
          <LoadedIssueForm path={path} beforeOpen={status === "AWAITING_OPEN"} />
        </>
      )}
    </QueryView>
  );
}

function LoadedIssueForm({ path, beforeOpen }: { path: EventPath; beforeOpen: boolean }) {
  const schedule = useQuery({ queryKey: eventPartKey(path, "schedule"), queryFn: () => getSchedule(path) });
  const staffSeats = useQuery({ queryKey: eventPartKey(path, "staff-seats"), queryFn: () => getStaffSeats(path) });
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });
  // 발권을 마치면 빈 칸에서 다시 시작한다
  const [round, setRound] = useState(0);

  return (
    <QueryView query={schedule}>
      {({ dates }) => (
        <QueryView query={staffSeats}>
          {({ sessions: openSessions }) => (
            <QueryView query={floorPlan}>
              {(plan) => {
                const openIds = new Set(openSessions.map(({ sessionId }) => sessionId));
                const sessions: SessionOption[] = dates.flatMap(({ date, sessions: ofDate }) =>
                  ofDate
                    .filter(({ sessionId }) => openIds.has(sessionId))
                    .map(({ sessionId, startTime, performers }) => ({ sessionId, date, startTime, performers })),
                );
                return sessions.length === 0 ? (
                  <NoOpenSession path={path} />
                ) : (
                  <InvitationIssueForm
                    key={round}
                    path={path}
                    plan={plan}
                    sessions={sessions}
                    staffSeats={openSessions}
                    beforeOpen={beforeOpen}
                    onReset={() => setRound(round + 1)}
                  />
                );
              }}
            </QueryView>
          )}
        </QueryView>
      )}
    </QueryView>
  );
}

function NoOpenSession({ path }: { path: EventPath }) {
  return (
    <EmptyState
      icon={CalendarX2}
      title="초대할 수 있는 회차가 없습니다"
      description="초대권은 그 회차가 끝날 때까지 발권할 수 있습니다."
      action={
        <ButtonLink href={invitationsPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
          초대권 목록으로 가기
        </ButtonLink>
      }
    />
  );
}
