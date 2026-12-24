"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CalendarX2 } from "lucide-react";
import { useState } from "react";
import { EventBreadcrumb } from "@/shared/layout/EventConsoleHeader";
import { QueryView } from "@/shared/layout/QueryView";
import { Card } from "@/shared/layout/Card";
import { useAction } from "@/shared/lib/useAction";
import { invitationsPage } from "@/shared/navigation/organizerPages";
import { describeSeats } from "@/shared/seatmap/describeSeats";
import { mapBounds } from "@/shared/seatmap/geometry";
import { ButtonLink } from "@/shared/ui/Button";
import { EmptyState } from "@/shared/ui/EmptyState";
import { PageHeader } from "@/shared/ui/PageHeader";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import {
  changeSeatExclusion,
  eventKey,
  eventPartKey,
  getEventWizard,
  getFloorPlan,
  getStaffSeats,
  type EventPath,
  type FloorPlan,
  type SessionStaffSeats,
} from "./eventSetupApi";
import { CANVAS_MARGIN, SeatCanvas } from "./SeatCanvas";
import { SeatExclusionField } from "./SeatExclusionField";
import { StaffReservationSection } from "./StaffReservationSection";
import { exclusionOf, type StaffSession } from "./staffSeats";
import { summarizeZones } from "./zoneSummary";

/** 판매를 시작한 뒤의 관계자석 정하기 — 좌석과 구역은 고치지 않고 회차마다 판매 제외만 바꾼다 */
export function StaffSeatsScreen({ organizerId, eventId }: { organizerId: string; eventId: string }) {
  const path = { organizerId: Number(organizerId), eventId: Number(eventId) };
  const event = useQuery({ queryKey: eventPartKey(path, "wizard"), queryFn: () => getEventWizard(path) });
  const floorPlan = useQuery({ queryKey: eventPartKey(path, "floor-plan"), queryFn: () => getFloorPlan(path) });
  const staffSeats = useQuery({ queryKey: eventPartKey(path, "staff-seats"), queryFn: () => getStaffSeats(path) });
  const listPage = invitationsPage(organizerId, eventId);

  return (
    <QueryView query={event}>
      {({ basicInformation: { title } }) => (
        <>
          <PageHeader
            breadcrumb={
              <EventBreadcrumb organizerId={path.organizerId} trail={[{ label: title }, { label: "관계자석 · 초대권", href: listPage }]} />
            }
            title="관계자석 정하기"
            description="관객에게 팔지 않고 초대권으로만 쓸 자리입니다. 바꾸는 순간 저장합니다."
          />
          <QueryView query={floorPlan}>
            {(plan) => (
              <QueryView query={staffSeats}>
                {({ sessions }) =>
                  sessions.length === 0 ? (
                    <EmptyState
                      icon={CalendarX2}
                      title="관계자석을 정할 수 있는 회차가 없습니다"
                      description="모든 회차가 끝났거나 취소됐습니다."
                      action={
                        <ButtonLink href={listPage} variant="secondary" size="medium">
                          초대권 목록으로 가기
                        </ButtonLink>
                      }
                    />
                  ) : (
                    <div className="flex flex-col gap-2xl">
                      {plan.blocks.length > 0 && <SeatExclusionEditor path={path} plan={plan} sessions={sessions} />}
                      <StaffReservationSection path={path} zones={plan.zones} description="좌석 번호가 없는 구역은 회차마다 몇 자리를 뺄지 수로 정합니다." />
                    </div>
                  )
                }
              </QueryView>
            )}
          </QueryView>
        </>
      )}
    </QueryView>
  );
}

/** 좌석 한 칸(20)을 32px로 그리는 배율. 넓은 배치도는 화면에 맞게 줄인다 */
const LARGEST_SCALE = 1.6;
const SMALLEST_SCALE = 0.8;
const CANVAS_WIDTH = 760;

type SeatExclusionEditorProps = { path: EventPath; plan: FloorPlan; sessions: readonly SessionStaffSeats[] };

function SeatExclusionEditor({ path, plan, sessions }: SeatExclusionEditorProps) {
  const queryClient = useQueryClient();
  const [selectedSeats, setSelectedSeats] = useState<ReadonlySet<number>>(new Set());
  const [staffSession, setStaffSession] = useState<StaffSession>("all");
  const exclusion = exclusionOf(sessions, staffSession);
  const seats = plan.blocks.flatMap((block) => block.seats).filter(({ seatId, active }) => active && selectedSeats.has(seatId));
  const { left, right } = mapBounds(plan.stagePosition, plan.blocks);
  const scale = Math.max(SMALLEST_SCALE, Math.min(LARGEST_SCALE, CANVAS_WIDTH / (right - left + 2 * CANVAS_MARGIN)));

  const exclude = useAction(async (excluded: boolean) => {
    await changeSeatExclusion(path, {
      seatIds: seats.map(({ seatId }) => seatId),
      excluded,
      sessionIds: staffSession === "all" ? undefined : [staffSession],
    });
    await queryClient.invalidateQueries({ queryKey: eventKey(path) });
  });

  return (
    <div className="flex flex-col items-start gap-xl lg:flex-row">
      <div className="flex w-full min-w-0 flex-1 flex-col gap-md">
        <div className="overflow-auto rounded-lg border border-border-default bg-bg-surface">
          <div className="mx-auto w-fit">
            <SeatCanvas plan={plan} scale={scale} selectedSeats={selectedSeats} excludedSeats={exclusion.excluded} onSelectSeats={setSelectedSeats} />
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-x-lg gap-y-2xs">
          {summarizeZones(plan)
            .filter(({ kind }) => kind === "DESIGNATED")
            .map(({ zoneId, name, color, seatCount }) => (
              <ZoneLegendItem key={zoneId} color={color} name={`${name} · ${seatCount}`} />
            ))}
          <span className="text-body-small text-text-secondary">자물쇠는 관계자석 {exclusion.excluded.size}</span>
        </div>
      </div>
      <div className="w-full shrink-0 lg:w-[320px]">
        <Card>
          <div className="flex flex-col gap-xs">
            <h2 aria-live="polite" className="text-heading-small text-text-primary">
              선택한 좌석 {seats.length}석
            </h2>
            <p className="line-clamp-3 text-body-small text-text-secondary">
              {seats.length > 0 ? describeSeats(plan.blocks, selectedSeats) : "좌석을 누르거나 빈 곳에서 끌어 고릅니다. 열 번호를 누르면 한 열을 고릅니다."}
            </p>
          </div>
          <SeatExclusionField
            seats={seats}
            sessions={sessions}
            staffSession={staffSession}
            onStaffSessionChange={setStaffSession}
            exclusion={exclusion}
            onExclude={exclude.run}
          />
          <p className="text-caption text-text-secondary">이미 팔렸거나 예매 중인 좌석은 뺄 수 없고, 초대권이 걸린 좌석은 회수해야 풀 수 있습니다.</p>
        </Card>
      </div>
    </div>
  );
}
