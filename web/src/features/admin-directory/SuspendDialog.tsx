"use client";

import { useState } from "react";
import { EVENT_STATUSES } from "@/shared/event/eventStatuses";
import { textOf } from "@/shared/lib/fieldValues";
import { formatNumber } from "@/shared/lib/money";
import { Banner } from "@/shared/ui/Banner";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormDialog } from "@/shared/ui/FormDialog";
import { TextArea } from "@/shared/ui/TextArea";
import { TextField } from "@/shared/ui/TextField";
import { suspendOrganizer, type OrganizerSuspension, type SuspensionStage } from "./directoryApi";

type Event = OrganizerSuspension["events"][number];

const TITLES: Record<SuspensionStage, string> = {
  NEW_EVENTS_BLOCKED: "정지 1단계 — 신규 개설 차단",
  SALES_STOPPED: "정지 2단계 — 판매 중단",
  FULL_REFUND: "정지 3단계 — 전원 환불",
  PERMANENT: "정지 4단계 — 영구 정지",
};

type SuspendDialogProps = {
  stage: SuspensionStage;
  suspension: OrganizerSuspension;
  onClose: () => void;
  onSuspended: () => Promise<void>;
};

/** 고른 단계의 정지 — 사유와 대상 행사를 적고, 되돌릴 수 없는 단계는 주최자명까지 적어 확인한다 */
export function SuspendDialog({ stage, suspension, onClose, onSuspended }: SuspendDialogProps) {
  const { organizerId, organizerName, operators } = suspension;
  const refunding = stage === "FULL_REFUND" || stage === "PERMANENT";
  const [includingPast, setIncludingPast] = useState(false);
  const [excluded, setExcluded] = useState<ReadonlySet<number>>(new Set());
  const [accomplices, setAccomplices] = useState<ReadonlySet<number>>(new Set());

  const candidates = suspension.events.filter((event) => isTarget(event, stage, includingPast));
  // 처음에는 모두 고른 상태다. 문제가 없는 행사만 뺀다
  const events = stage === "PERMANENT" ? candidates : candidates.filter(({ eventId }) => !excluded.has(eventId));
  const bookersOf = (event: Event) => (includingPast ? event.allBookers : event.bookers);
  const bookers = events.reduce((sum, event) => sum + bookersOf(event), 0);

  return (
    <FormDialog
      title={TITLES[stage]}
      submitLabel={refunding && bookers > 0 ? `${formatNumber(bookers)}명 전원 환불 실행` : "정지하기"}
      submitVariant={refunding ? "danger" : undefined}
      onClose={onClose}
      onSubmit={async (values) => {
        await suspendOrganizer(organizerId, {
          stage,
          reason: textOf(values, "reason").trim(),
          eventIds: stage === "SALES_STOPPED" || stage === "FULL_REFUND" ? events.map(({ eventId }) => eventId) : [],
          includingPast,
          organizerName: refunding ? textOf(values, "organizerName") : null,
          accompliceStaffIds: stage === "PERMANENT" ? [...accomplices] : [],
        });
        await onSuspended();
      }}
      fieldOfCode={{ ORGANIZER_NAME_MISMATCH: "organizerName" }}
    >
      {(fieldErrors) => (
        <>
          {refunding && (
            <Banner
              tone="danger"
              title={`행사 ${events.length}개, 예매자 ${formatNumber(bookers)}명이 전원 환불되고 회차가 취소됩니다. 되돌릴 수 없습니다.`}
            >
              {stage === "PERMANENT" && "주최자를 닫고 소유자를 차단하며, 정산 대기금은 보류합니다."}
            </Banner>
          )}
          {stage !== "NEW_EVENTS_BLOCKED" && (
            <EventChoice
              events={candidates}
              excluded={excluded}
              onChange={stage === "PERMANENT" ? undefined : setExcluded}
              bookersOf={bookersOf}
            />
          )}
          {refunding && (
            <CheckboxField
              label="지난 회차도 환불"
              description="공연이 열리지 않은 경우에만"
              checked={includingPast}
              onChange={(event) => setIncludingPast(event.target.checked)}
            />
          )}
          {stage === "PERMANENT" && operators.length > 0 && (
            <fieldset className="flex flex-col">
              <legend className="text-label-medium text-text-primary">함께 차단할 운영자 (가담한 경우)</legend>
              {operators.map(({ staffAccountId, nickname, email }) => (
                <CheckboxField
                  key={staffAccountId}
                  label={nickname}
                  description={email}
                  checked={accomplices.has(staffAccountId)}
                  onChange={() => setAccomplices(toggled(accomplices, staffAccountId))}
                />
              ))}
            </fieldset>
          )}
          <TextArea name="reason" label="사유" helper="운영진에게 이메일로 갑니다" error={fieldErrors.reason} />
          {refunding && (
            <TextField
              size="medium"
              name="organizerName"
              label="확인을 위해 주최자명을 입력하세요"
              helper={organizerName}
              autoComplete="off"
              error={fieldErrors.organizerName}
            />
          )}
        </>
      )}
    </FormDialog>
  );
}

type EventChoiceProps = {
  events: readonly Event[];
  excluded: ReadonlySet<number>;
  /** 없으면 고를 수 없고 모두 대상이다 */
  onChange?: (excluded: ReadonlySet<number>) => void;
  bookersOf: (event: Event) => number;
};

function EventChoice({ events, excluded, onChange, bookersOf }: EventChoiceProps) {
  if (events.length === 0) {
    return <p>대상이 되는 행사가 없습니다.</p>;
  }
  return (
    <fieldset className="flex flex-col">
      <legend className="text-label-medium text-text-primary">대상 행사</legend>
      {events.map((event) => (
        <CheckboxField
          key={event.eventId}
          label={`${event.title} · 예매자 ${formatNumber(bookersOf(event))}명`}
          description={event.salesHeld ? `${EVENT_STATUSES[event.status].name} · 이미 정지로 멈춤` : EVENT_STATUSES[event.status].name}
          disabled={!onChange}
          checked={!excluded.has(event.eventId)}
          onChange={() => onChange?.(toggled(excluded, event.eventId))}
        />
      ))}
    </fieldset>
  );
}

/** 이 단계에서 멈추거나 환불할 수 있는 행사 — 끝난 행사는 지난 회차까지 환불할 때만 */
function isTarget({ status }: Event, stage: SuspensionStage, includingPast: boolean): boolean {
  if (stage === "SALES_STOPPED") {
    return status === "AWAITING_OPEN" || status === "ON_SALE" || status === "SALES_PAUSED";
  }
  return status !== "ENDED" || includingPast;
}

function toggled(ids: ReadonlySet<number>, id: number): ReadonlySet<number> {
  const next = new Set(ids);
  if (!next.delete(id)) {
    next.add(id);
  }
  return next;
}
