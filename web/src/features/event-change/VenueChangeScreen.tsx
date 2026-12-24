"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { eventPartKey, type EventPath } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { textOf } from "@/shared/lib/fieldValues";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { bookingStatusPage, eventSettingsPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import {
  getNewFloorPlan,
  getVenueChangeForm,
  requestVenueChange,
  type MovingSession,
  type NewFloorPlan,
  type VenueChangeForm,
} from "./eventChangeApi";
import { EventChangePage } from "./EventChangePage";
import { NewFloorPlanSection } from "./NewFloorPlanSection";
import { proposedSeating, type Seating } from "./reassignment";
import { SessionTimeFields } from "./SessionTimeFields";
import { useFinishChange } from "./useFinishChange";

/** 장소 변경 신청 — 배치가 같으면 좌석 번호 그대로, 다르면 새 배치도를 그려 다시 앉힌다 */
export function VenueChangeScreen({ path }: { path: EventPath }) {
  const form = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "venue-change"],
    queryFn: () => getVenueChangeForm(path),
    refetchOnMount: "always",
  });
  const floorPlan = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "new-floor-plan"],
    queryFn: () => getNewFloorPlan(path),
    refetchOnMount: "always",
  });

  return (
    <EventChangePage path={path} title="장소 변경 신청" description={form.data && describe(form.data)}>
      <QueryView query={form}>
        {(loaded) =>
          loaded.needsApproval ? (
            <QueryView query={floorPlan}>{(plan) => <VenueForm path={path} form={loaded} floorPlan={plan} />}</QueryView>
          ) : (
            <ChangeInSettings path={path} />
          )
        }
      </QueryView>
    </EventChangePage>
  );
}

/** 첫 회차 3/10 (화) 19:30 · 예매 140장 · 초대권 6장 */
function describe({ sessions, bookingTickets, invitationTickets }: VenueChangeForm): string {
  return [
    sessions[0] && `첫 회차 ${formatSession(sessions[0].current)}`,
    `예매 ${formatNumber(bookingTickets)}장`,
    invitationTickets > 0 && `초대권 ${formatNumber(invitationTickets)}장`,
  ]
    .filter(Boolean)
    .join(" · ");
}

function ChangeInSettings({ path }: { path: EventPath }) {
  return (
    <Banner
      title="승인 없이 바로 바꿀 수 있습니다"
      action={
        <ButtonLink href={eventSettingsPage(path.organizerId, path.eventId)} variant="tertiary" size="medium">
          설정에서 바꾸기
        </ButtonLink>
      }
    >
      아직 예매가 열리지 않았고 초대권도 없습니다.
    </Banner>
  );
}

function VenueForm({ path, form, floorPlan }: { path: EventPath; form: VenueChangeForm; floorPlan: NewFloorPlan }) {
  const finish = useFinishChange(path);
  const [layoutDiffers, setLayoutDiffers] = useState(floorPlan.draftEventId != null);
  /** 주최자가 조정한 자리. 안이 바뀌면 처음부터 다시 정한다 */
  const [adjusted, setAdjusted] = useState<{ plan: NewFloorPlan; seating: Seating }>();
  const seating = adjusted?.plan === floorPlan ? adjusted.seating : undefined;
  const [movedSessions, setMovedSessions] = useState<ReadonlySet<number>>(new Set());
  const floorPlanReady = floorPlan.draftEventId != null && floorPlan.zonesMatch && floorPlan.reassignment.shortages.length === 0;
  const movable = form.sessions.filter(({ movable }) => movable);

  const { submit, pending, fieldErrors, formError } = useSubmit(async (values: FormData) => {
    await requestVenueChange(path, {
      venueName: textOf(values, "venueName"),
      venueAddress: textOf(values, "venueAddress"),
      venueDetails: textOf(values, "venueDetails").trim() || null,
      mapLink: textOf(values, "mapLink").trim() || null,
      sessions: movable
        .filter(({ sessionId }) => movedSessions.has(sessionId))
        .map(({ sessionId }) => ({
          sessionId,
          date: textOf(values, `session-${sessionId}-date`),
          startTime: textOf(values, `session-${sessionId}-startTime`) || null,
          endTime: textOf(values, `session-${sessionId}-endTime`) || null,
        })),
      newFloorPlan: layoutDiffers,
      seats: layoutDiffers && seating ? [...seating].map(([ticketId, seatId]) => ({ ticketId, seatId })) : null,
      reason: textOf(values, "reason"),
    });
    finish("장소 변경을 신청했습니다");
  });

  return (
    <Card>
      <Form onSubmit={submit} fieldErrors={fieldErrors} className="flex flex-col gap-md">
        <p className="text-body-small text-text-secondary">
          지금 장소: {form.current.name} · {form.current.address}
        </p>
        <TextField size="medium" label="새 장소" name="venueName" maxLength={100} autoComplete="off" error={fieldErrors.venueName} />
        <TextField size="medium" label="주소" name="venueAddress" autoComplete="off" error={fieldErrors.venueAddress} />
        <TextField
          size="medium"
          label="상세 안내 (선택)"
          name="venueDetails"
          helper="비우면 지금 적힌 안내를 지웁니다"
          error={fieldErrors.venueDetails}
        />
        <TextField
          size="medium"
          label="지도 링크 (선택)"
          name="mapLink"
          inputMode="url"
          helper="비우면 지금 적힌 링크를 지웁니다"
          error={fieldErrors.mapLink}
        />
        <RadioGroup label="좌석 배치" stacked>
          <RadioField
            name="layout"
            checked={!layoutDiffers}
            onChange={() => setLayoutDiffers(false)}
            label="좌석 번호를 그대로 씁니다"
            description="새 장소에서도 같은 열과 번호에 앉을 수 있을 때"
          />
          <RadioField
            name="layout"
            checked={layoutDiffers}
            onChange={() => setLayoutDiffers(true)}
            label="좌석 배치가 다릅니다"
            description="새 배치도를 그리면 산 분을 같은 구역의 새 자리로 옮깁니다. 첫 회차 전에만 됩니다"
          />
        </RadioGroup>
        {layoutDiffers && (
          <NewFloorPlanSection
            path={path}
            floorPlan={floorPlan}
            seating={seating ?? proposedSeating(floorPlan.reassignment.groups)}
            onSeatingChange={(next) => setAdjusted({ plan: floorPlan, seating: next })}
          />
        )}
        {movable.length > 0 && (
          <MovedSessions sessions={movable} moved={movedSessions} onMovedChange={setMovedSessions} fieldErrors={fieldErrors} />
        )}
        <TextArea label="사유 (예매자에게 전달됩니다)" name="reason" maxLength={200} error={fieldErrors.reason} />
        <p className="text-body-small text-text-secondary">
          승인되면 예매자 전원에게 문자와 이메일이 가고, 그 표는 공제 없이 취소할 수 있습니다.
        </p>
        {form.alreadyPending && (
          <Banner title="이미 승인을 기다리는 신청이 있습니다">바꾸려면 예매 현황에서 거둔 뒤 다시 신청해 주세요.</Banner>
        )}
        <FormError error={formError} />
        <div className="flex justify-end gap-xs">
          <ButtonLink href={bookingStatusPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
            취소
          </ButtonLink>
          <Button type="submit" size="medium" pending={pending} disabled={form.alreadyPending || (layoutDiffers && !floorPlanReady)}>
            관리자에게 신청
          </Button>
        </div>
      </Form>
    </Card>
  );
}

type MovedSessionsProps = {
  sessions: readonly MovingSession[];
  moved: ReadonlySet<number>;
  onMovedChange: (moved: ReadonlySet<number>) => void;
  fieldErrors: Readonly<Record<string, string>>;
};

/** 장소와 함께 일시도 바뀌는 회차 */
function MovedSessions({ sessions, moved, onMovedChange, fieldErrors }: MovedSessionsProps) {
  function toggle(sessionId: number, checked: boolean) {
    const next = new Set(moved);
    if (checked) {
      next.add(sessionId);
    } else {
      next.delete(sessionId);
    }
    onMovedChange(next);
  }

  return (
    <fieldset className="flex flex-col gap-2xs">
      <legend className="text-label-medium text-text-primary">일시도 바뀌는 회차 (선택)</legend>
      {sessions.map(({ sessionId, current }) => (
        <div key={sessionId} className="flex flex-col gap-xs">
          <CheckboxField label={formatSession(current)} checked={moved.has(sessionId)} onChange={(event) => toggle(sessionId, event.target.checked)} />
          {moved.has(sessionId) && <SessionTimeFields current={current} prefix={`session-${sessionId}-`} fieldErrors={fieldErrors} />}
        </div>
      ))}
    </fieldset>
  );
}
