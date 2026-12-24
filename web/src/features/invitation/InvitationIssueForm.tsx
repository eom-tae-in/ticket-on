"use client";

import { keepPreviousData, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import { eventKey, eventPartKey, type EventPath, type FloorPlan, type SessionStaffSeats } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { textOf } from "@/shared/lib/fieldValues";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { invitationsPage } from "@/shared/navigation/organizerPages";
import { describeSeats } from "@/shared/seatmap/describeSeats";
import { Button } from "@/shared/ui/Button";
import { CheckboxGroup } from "@/shared/ui/CheckboxGroup";
import { Chip } from "@/shared/ui/Chip";
import { Form } from "@/shared/ui/Form";
import { FormError } from "@/shared/ui/FormError";
import { QuantityStepper } from "@/shared/ui/QuantityStepper";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { Select } from "@/shared/ui/Select";
import { TextField } from "@/shared/ui/TextField";
import { ConfirmBeforeOpenDialog } from "./ConfirmBeforeOpenDialog";
import {
  getInvitablePlaces,
  getRecommendedSeats,
  issueInvitations,
  type Delivery,
  type Guest,
  type InvitationKind,
  type IssuedInvitation,
} from "./invitationApi";
import { contactOf, DELIVERY_NAMES } from "./invitationText";
import { InvitationSeatMap } from "./InvitationSeatMap";
import { IssuedDialog } from "./IssuedDialog";
import { countStaffSeats } from "./staffSeatCounts";

export type SessionOption = { sessionId: number; date: string; startTime?: string | null; performers?: string | null };

/** 한 번에 발권하는 가장 많은 장수. 넘으면 서버가 거절한다 */
const MAX_TICKETS = 200;
const DELIVERIES: readonly Delivery[] = ["COPY_LINK", "SMS", "EMAIL"];
/** 구역을 가리지 않고 좌석을 고른다 */
const ALL_SEATS = "all";

type InvitationIssueFormProps = {
  path: EventPath;
  plan: FloorPlan;
  /** 끝나지 않은 회차 — 날짜 순 */
  sessions: readonly SessionOption[];
  staffSeats: readonly SessionStaffSeats[];
  /** 판매 대기 — 발권할 때마다 수정 제한을 확인받는다 */
  beforeOpen: boolean;
  /** 발권을 마쳐 빈 칸으로 다시 시작한다 */
  onReset: () => void;
};

export function InvitationIssueForm({ path, plan, sessions, staffSeats, beforeOpen, onReset }: InvitationIssueFormProps) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const places = placesOf(plan);
  const [place, setPlace] = useState(places[0]?.value ?? ALL_SEATS);
  const [chosenSessions, setChosenSessions] = useState<ReadonlySet<number>>(() => new Set([sessions[0].sessionId]));
  const [kind, setKind] = useState<InvitationKind>("INDIVIDUAL");
  const [wantedCount, setWantedCount] = useState(1);
  /** 직접 고른 좌석. 없으면 추천을 따른다 */
  const [picked, setPicked] = useState<ReadonlySet<number>>();
  const [wantedDelivery, setWantedDelivery] = useState<Delivery>("COPY_LINK");
  const [values, setValues] = useState<FormData>();
  const [confirming, setConfirming] = useState(false);
  const [issued, setIssued] = useState<{ delivery: Delivery; invitations: IssuedInvitation[] }>();

  const zone = plan.zones.find(({ zoneId }) => String(zoneId) === place);
  const quantityZone = zone?.kind === "QUANTITY" ? zone : undefined;
  // 좌석이 있는 초대권은 회차가 하나다. 여러 날은 수량형만 된다
  const sessionIds = sessions.map(({ sessionId }) => sessionId).filter((sessionId) => chosenSessions.has(sessionId));
  const sessionId = sessionIds[0];
  const invitable = useQuery({
    queryKey: [...eventPartKey(path, "invitable-places"), sessionIds],
    queryFn: () => getInvitablePlaces(path, sessionIds),
    enabled: sessionIds.length > 0,
    placeholderData: keepPreviousData,
  });

  const seats = plan.blocks.flatMap((block) => block.seats);
  const inPlace = new Set(seats.filter(({ zoneId }) => !zone || zoneId === zone.zoneId).map(({ seatId }) => seatId));
  const usableSeats = new Set((invitable.data?.seatIds ?? []).filter((seatId) => inPlace.has(seatId)));
  const available = quantityZone
    ? (invitable.data?.quantityZones.find(({ zoneId }) => zoneId === quantityZone.zoneId)?.headcount ?? 0)
    : usableSeats.size;
  const largestCount = Math.min(available, MAX_TICKETS);

  const recommendedCount = Math.min(wantedCount, largestCount);
  const recommendation = useQuery({
    queryKey: [...eventPartKey(path, "recommended-seats"), sessionId, place, recommendedCount],
    queryFn: () => getRecommendedSeats(path, { sessionId, zoneId: zone?.zoneId, count: recommendedCount }),
    enabled: !quantityZone && !picked && sessionId !== undefined && recommendedCount > 0,
    placeholderData: keepPreviousData,
  });
  const recommended = recommendedCount > 0 ? (recommendation.data?.seatIds ?? []) : [];
  const selectedSeats = new Set((picked ? [...picked] : recommended).filter((seatId) => usableSeats.has(seatId)));
  // 발권하는 순서는 배치도의 순서 — 앞 열부터, 같은 열은 번호 순
  const orderedSeats = plan.blocks.flatMap((block) =>
    block.seats
      .filter(({ seatId }) => selectedSeats.has(seatId))
      .map(({ seatId, zoneId, row, number }) => ({
        seatId,
        label: [plan.zones.find((each) => each.zoneId === zoneId)?.name, plan.blocks.length > 1 && block.name, `${row}열 ${number}번`]
          .filter(Boolean)
          .join(" "),
      })),
  );
  const count = quantityZone ? recommendedCount : picked ? selectedSeats.size : recommendedCount;
  const guestCount = kind === "GROUP" ? 1 : count;

  const contacts = Array.from({ length: guestCount }, (_, index) => contactOf(values ? textOf(values, `contact-${index}`) : ""));
  const canDeliver: Record<Delivery, boolean> = {
    COPY_LINK: true,
    SMS: contacts.length > 0 && contacts.every(({ phoneNumber }) => phoneNumber),
    EMAIL: contacts.length > 0 && contacts.every(({ email }) => email),
  };
  const delivery = canDeliver[wantedDelivery] ? wantedDelivery : "COPY_LINK";

  const { submit, pending, fieldErrors, formError } = useSubmit(async (formValues: FormData, confirmed: boolean) => {
    try {
      const invitations = await issueInvitations(path, {
        kind,
        sessionIds: quantityZone ? sessionIds : [sessionId],
        quantityZoneId: quantityZone?.zoneId ?? null,
        guests: Array.from({ length: guestCount }, (_, index): Guest => ({
          recipient: textOf(formValues, `recipient-${index}`),
          ...contactOf(textOf(formValues, `contact-${index}`)),
          ...(quantityZone
            ? { headcount: kind === "GROUP" ? count : 1 }
            : { seatIds: kind === "GROUP" ? orderedSeats.map(({ seatId }) => seatId) : [orderedSeats[index].seatId] }),
        })),
        delivery,
        confirmed,
      });
      setConfirming(false);
      setIssued({ delivery, invitations });
    } catch (error) {
      const needsConfirmation = error instanceof ApiError && error.code === "INVITATION_CONFIRMATION_REQUIRED";
      setConfirming(needsConfirmation);
      // 그새 다른 사람이 쓴 자리일 수 있다
      if (!needsConfirmation) {
        await queryClient.invalidateQueries({ queryKey: eventPartKey(path, "invitable-places") });
        await queryClient.invalidateQueries({ queryKey: eventPartKey(path, "recommended-seats") });
        throw error;
      }
    }
  });

  /** 남은 자리를 새로 세고 빈 칸으로 돌린다 */
  async function startOver() {
    await queryClient.invalidateQueries({ queryKey: eventKey(path) });
    onReset();
  }

  function changePlace(next: string) {
    setPlace(next);
    setPicked(undefined);
    const nextZone = plan.zones.find(({ zoneId }) => String(zoneId) === next);
    if (nextZone?.kind !== "QUANTITY" && sessionId !== undefined) {
      setChosenSessions(new Set([sessionId]));
    }
  }

  function toggleSeat(seatId: number) {
    const next = new Set(selectedSeats);
    if (!next.delete(seatId)) {
      next.add(seatId);
    }
    setPicked(next);
  }

  const missingSeats = !quantityZone && !picked && !recommendation.isPending && recommended.length < recommendedCount;
  const canIssue = count > 0 && sessionIds.length > 0 && (!!quantityZone || (selectedSeats.size === count && !recommendation.isPlaceholderData));

  return (
    <div className="flex flex-col gap-xl">
      <div className="flex flex-col items-start gap-xl lg:flex-row">
        <div className="w-full max-w-[760px] min-w-0 flex-1">
          <Card>
            <Form
              onSubmit={(formValues) => submit(formValues, false)}
              onValuesChange={setValues}
              fieldErrors={fieldErrors}
              className="flex flex-col gap-xl"
            >
              {places.length > 1 && (
                <Select size="medium" label="구역" value={place} options={places} onChange={(event) => changePlace(event.target.value)} />
              )}
              {quantityZone && sessions.length > 1 ? (
                <CheckboxGroup
                  label="회차"
                  helper="여러 날을 고르면 한 사람이 티켓 한 장으로 날마다 들어갑니다"
                  options={sessions.map((session) => ({ id: session.sessionId, label: describeSession(session) }))}
                  selected={chosenSessions}
                  onChange={setChosenSessions}
                  error={sessionIds.length === 0 ? "회차를 골라 주세요." : undefined}
                />
              ) : (
                <Select
                  size="medium"
                  label="회차"
                  value={String(sessionId)}
                  options={sessions.map((session) => ({ value: String(session.sessionId), label: describeSession(session) }))}
                  onChange={(event) => {
                    setChosenSessions(new Set([Number(event.target.value)]));
                    setPicked(undefined);
                  }}
                />
              )}
              <RadioGroup label="방식" stacked>
                <RadioField
                  name="kind"
                  label="개별 초대"
                  description="받는 사람을 각각 안다 — 좌석마다 이름, 좌석 수만큼 링크"
                  checked={kind === "INDIVIDUAL"}
                  onChange={() => setKind("INDIVIDUAL")}
                />
                <RadioField
                  name="kind"
                  label="단체 초대"
                  description="누가 올지 모른다 — 대표자 하나, 링크 하나를 담당자가 나눔"
                  checked={kind === "GROUP"}
                  onChange={() => setKind("GROUP")}
                />
              </RadioGroup>
              {kind === "GROUP" && <RecipientField index={0} fieldErrors={fieldErrors} />}
              <div className="flex flex-wrap items-end justify-between gap-md">
                <div className="flex min-w-0 flex-col gap-2xs">
                  <p className="text-label-medium text-text-primary">{quantityZone ? "사람 수" : "좌석 수"}</p>
                  <p className="text-body-small text-text-secondary">
                    {invitable.isPending ? "쓸 수 있는 자리를 세는 중" : describeAvailable(staffSeats, sessionIds, zone, inPlace, available)}
                  </p>
                </div>
                {quantityZone ? (
                  <div className="w-[120px]">
                    <TextField
                      size="medium"
                      type="number"
                      min={1}
                      max={largestCount}
                      label="사람 수"
                      labelHidden
                      value={count}
                      onChange={(event) => setWantedCount(Math.max(1, Math.trunc(Number(event.target.value)) || 1))}
                    />
                  </div>
                ) : (
                  <QuantityStepper
                    label="좌석 수"
                    value={count}
                    min={1}
                    max={largestCount}
                    onChange={(next) => {
                      setWantedCount(next);
                      setPicked(undefined);
                    }}
                  />
                )}
              </div>
              {kind === "INDIVIDUAL" &&
                Array.from({ length: guestCount }, (_, index) => (
                  <fieldset key={index} className="flex flex-col gap-md rounded-md border border-border-default p-md">
                    <legend className="px-2xs text-label-medium text-text-primary">
                      {quantityZone ? `${index + 1}번째` : (orderedSeats[index]?.label ?? `${index + 1}번째 좌석`)}
                    </legend>
                    <RecipientField index={index} fieldErrors={fieldErrors} />
                    <ContactField index={index} label="연락처 (선택)" fieldErrors={fieldErrors} />
                  </fieldset>
                ))}
              <div role="group" aria-label="전달" className="flex flex-col gap-2xs">
                <p className="text-label-medium text-text-primary">전달</p>
                <div className="flex flex-wrap gap-x-xs">
                  {DELIVERIES.map((option) => (
                    <Chip key={option} selected={delivery === option} disabled={!canDeliver[option]} onClick={() => setWantedDelivery(option)}>
                      {DELIVERY_NAMES[option]}
                    </Chip>
                  ))}
                </div>
                {guestCount > 1 && (
                  <p className="text-caption text-text-secondary">받는 사람 모두의 휴대폰 번호를 적으면 문자로, 모두의 이메일을 적으면 이메일로 보낼 수 있습니다</p>
                )}
              </div>
              {kind === "GROUP" && <ContactField index={0} label="담당자 연락처 (선택)" fieldErrors={fieldErrors} />}
              <FormError error={formError} />
              <div className="flex justify-end">
                <Button type="submit" size="medium" pending={pending} disabled={!canIssue}>
                  {count}장 발권
                </Button>
              </div>
            </Form>
          </Card>
        </div>
        {!quantityZone && plan.blocks.length > 0 && (
          <div className="w-full shrink-0 lg:w-[420px]">
            <Card title={picked ? "직접 고르기" : "연석 추천"}>
              <p aria-live="polite" className="text-body-small text-text-secondary">
                {picked
                  ? "색이 있는 자리를 눌러 고르거나 뺍니다."
                  : missingSeats
                    ? "붙어 있는 자리가 모자랍니다. 좌석 수를 줄이거나 직접 골라 주세요."
                    : describeRecommendation(recommendedCount, recommendation.data?.rowCount)}
              </p>
              <InvitationSeatMap
                plan={plan}
                usableSeats={usableSeats}
                selectedSeats={selectedSeats}
                onToggle={picked && toggleSeat}
              />
              <div className="flex flex-col gap-2xs text-body-small text-text-secondary">
                {selectedSeats.size > 0 && <p>선택: {describeSeats(plan.blocks, selectedSeats)}</p>}
                <p>고를 수 있는 자리 = 관계자석(판매 제외)만 · 예매가 마감된 뒤엔 남은 일반 좌석도</p>
              </div>
              <div>
                <Button variant="secondary" size="medium" disabled={usableSeats.size === 0} onClick={() => setPicked(picked ? undefined : selectedSeats)}>
                  {picked ? "추천받기" : "직접 고르기"}
                </Button>
              </div>
            </Card>
          </div>
        )}
      </div>
      <p className="text-caption text-text-secondary">
        {!beforeOpen && "판매를 시작한 행사라 발권해도 확인 창이 뜨지 않습니다 — 이미 같은 수정 제한이 걸려 있습니다. "}
        발권은 결제가 없고, 판매 통계와 따로 셉니다.
      </p>
      <ConfirmBeforeOpenDialog
        open={confirming}
        pending={pending}
        onConfirm={() => values && submit(values, true)}
        onClose={() => setConfirming(false)}
      />
      {issued && (
        <IssuedDialog
          {...issued}
          onIssueMore={startOver}
          onClose={async () => {
            await startOver();
            router.push(invitationsPage(path.organizerId, path.eventId));
          }}
        />
      )}
    </div>
  );
}

type GuestFieldProps = { index: number; fieldErrors: Readonly<Record<string, string>> };

function RecipientField({ index, fieldErrors }: GuestFieldProps) {
  return (
    <TextField
      size="medium"
      name={`recipient-${index}`}
      label="받는 사람 / 용도"
      autoComplete="off"
      helper={index === 0 ? '사람이 아니어도 됩니다 — "기자석", "음향 콘솔"처럼' : undefined}
      error={fieldErrors[`guests[${index}].recipient`]}
    />
  );
}

function ContactField({ index, label, fieldErrors }: GuestFieldProps & { label: string }) {
  return (
    <TextField
      size="medium"
      name={`contact-${index}`}
      label={label}
      autoComplete="off"
      placeholder="010-0000-0000 또는 이메일"
      helper={index === 0 ? "적으면 문자·이메일로 보낼 수 있고, 현장 수동 검색에도 찾힙니다" : undefined}
      error={fieldErrors[`guests[${index}].phoneNumber`] ?? fieldErrors[`guests[${index}].email`]}
    />
  );
}

/** 고를 수 있는 구역. 지정형이 둘 이상이면 구역을 가리지 않는 것을 앞에 둔다 */
function placesOf({ zones }: FloorPlan): { value: string; label: string }[] {
  const designated = zones.filter(({ kind }) => kind === "DESIGNATED");
  const quantity = zones.filter(({ kind }) => kind === "QUANTITY");
  return [
    ...(designated.length > 1 ? [{ value: ALL_SEATS, label: "모든 좌석" }] : []),
    ...[...designated, ...quantity].map(({ zoneId, name }) => ({ value: String(zoneId), label: name })),
  ];
}

/** 3/21 (토) 14:00 · 김배우 · 박배우 */
function describeSession(session: SessionOption): string {
  return [formatSession(session), session.performers].filter(Boolean).join(" · ");
}

function describeRecommendation(count: number, rowCount: number | undefined): string {
  if (count === 0) {
    return "초대할 수 있는 자리가 없습니다. 관계자석을 먼저 정해 주세요.";
  }
  if (rowCount === 2) {
    return `같은 열에 ${count}석이 없어 앞뒤 두 열로 나눴습니다. 통로는 건너지 않습니다.`;
  }
  return count === 1 ? "앞 열부터 찾은 자리입니다." : `같은 열에 붙어 있는 ${count}석입니다. 통로는 건너지 않습니다.`;
}

/** 이 회차 관계자석 6석 중 남은 6석. 예매가 마감된 회차면 남은 일반 좌석도 센다 */
function describeAvailable(
  staffSeats: readonly SessionStaffSeats[],
  sessionIds: readonly number[],
  zone: FloorPlan["zones"][number] | undefined,
  seatIds: ReadonlySet<number>,
  available: number,
): string {
  if (sessionIds.length > 1) {
    return `고른 날마다 ${formatNumber(available)}명까지 초대할 수 있습니다`;
  }
  const { staff, remaining } = countStaffSeats(
    staffSeats
      .filter(({ sessionId }) => sessionId === sessionIds[0])
      .map((session) =>
        zone?.kind === "QUANTITY"
          ? { ...session, excludedSeatIds: [], quantityZones: session.quantityZones.filter(({ zoneId }) => zoneId === zone.zoneId) }
          : { ...session, excludedSeatIds: session.excludedSeatIds.filter((seatId) => seatIds.has(seatId)), quantityZones: [] },
      ),
  );
  const general = available - remaining;
  return `이 회차 관계자석 ${formatNumber(staff)}석 중 남은 ${formatNumber(remaining)}석${general > 0 ? ` · 남은 일반 좌석 ${formatNumber(general)}석` : ""}`;
}
