"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { RefundLines } from "@/shared/event/RefundLines";
import { FactBox } from "@/shared/layout/FactBox";
import { QueryView } from "@/shared/layout/QueryView";
import { formatTime } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { minutesBetween, momentAfter } from "@/shared/lib/performanceTime";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { ConfirmedButton } from "@/shared/ui/ConfirmedButton";
import { FormError } from "@/shared/ui/FormError";
import { Select } from "@/shared/ui/Select";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextField } from "@/shared/ui/TextField";
import {
  announcePerformerChange,
  eventReportsKey,
  getDelayImpact,
  getPerformerChange,
  handleDelay,
  type DelayImpact,
  type EventReports,
  type PerformerChange,
} from "./adminReviewApi";
import { useFinishTask } from "./useFinishTask";

type OnBehalfProps = {
  eventId: number;
  /** 처리할 수 있는 회차. 하나 이상 */
  sessions: EventReports["sessions"];
};

/** 출연자 변경을 주최자 대신 알린다 (docs/08 "출연자 변경") */
export function PerformerChangeOnBehalf({ eventId, sessions }: OnBehalfProps) {
  const [sessionId, setSessionId] = useState(sessions[0].sessionId);
  const change = useQuery({
    queryKey: [...eventReportsKey(eventId), "performer-change", sessionId],
    queryFn: () => getPerformerChange(eventId, sessionId),
  });
  return (
    <>
      <SessionSelect sessions={sessions} value={sessionId} onChange={setSessionId} />
      <QueryView query={change}>
        {(loaded) => <PerformerChangeForm key={sessionId} eventId={eventId} sessionId={sessionId} change={loaded} />}
      </QueryView>
    </>
  );
}

type PerformerChangeFormProps = { eventId: number; sessionId: number; change: PerformerChange };

function PerformerChangeForm({ eventId, sessionId, change: { performers: current, bookers, tickets } }: PerformerChangeFormProps) {
  const finish = useFinishTask(eventReportsKey(eventId));
  const [description, setDescription] = useState("");
  const [performers, setPerformers] = useState(current ?? "");
  const { submit, pending, fieldErrors, formError } = useSubmit(async () => {
    await announcePerformerChange(eventId, sessionId, { description: description.trim(), performers: current ? performers.trim() : null });
    await finish("출연자 변경을 대신 알렸습니다");
  });

  return (
    <>
      <TextField
        size="medium"
        label="바뀐 내용"
        helper="관객에게 이대로 갑니다"
        placeholder="주연 김배우 → 박배우 (건강 문제)"
        maxLength={100}
        autoComplete="off"
        value={description}
        onChange={(event) => setDescription(event.target.value)}
        error={fieldErrors.description}
      />
      {current && (
        <TextField
          size="medium"
          label="이 회차의 출연"
          helper="행사 페이지에 보이는 출연 칸을 함께 바꿉니다"
          maxLength={100}
          autoComplete="off"
          value={performers}
          onChange={(event) => setPerformers(event.target.value)}
          error={fieldErrors.performers}
        />
      )}
      <FormError error={formError} />
      <ConfirmedButton
        label="대신 알리기"
        title="출연자 변경을 대신 알릴까요?"
        pending={pending}
        disabled={description.trim() === ""}
        onConfirm={() => submit()}
      >
        예매자 {formatNumber(bookers)}명({formatNumber(tickets)}장)에게 알립니다. 그 회차 표는 시작 전까지 공제 없이 취소할 수 있고,
        취소하면 10%를 배상합니다. 배상은 주최자의 정산에서 빼며, 되돌릴 수 없습니다.
      </ConfirmedButton>
    </>
  );
}

/** 공연 지연을 주최자 대신 처리한다 (docs/08 "공연 지연") */
export function DelayOnBehalf({ eventId, sessions }: OnBehalfProps) {
  const [sessionId, setSessionId] = useState(sessions[0].sessionId);
  const impact = useQuery({
    queryKey: [...eventReportsKey(eventId), "delay", sessionId],
    queryFn: () => getDelayImpact(eventId, sessionId),
  });
  return (
    <>
      <SessionSelect sessions={sessions} value={sessionId} onChange={setSessionId} />
      <QueryView query={impact}>
        {(loaded) => <DelayForm key={sessionId} eventId={eventId} sessionId={sessionId} impact={loaded} />}
      </QueryView>
    </>
  );
}

function DelayForm({ eventId, sessionId, impact }: { eventId: number; sessionId: number; impact: DelayImpact }) {
  const { startsAt, refundableFrom, tickets, refundLines, refundAmount } = impact;
  const finish = useFinishTask(eventReportsKey(eventId));
  const [startedTime, setStartedTime] = useState("");
  const actualStart = momentAfter(startsAt, startedTime);
  const refundable = !!actualStart && Date.parse(actualStart) >= Date.parse(refundableFrom);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (at: string) => {
    const refunded = await handleDelay(eventId, sessionId, at);
    await finish(`${formatNumber(refunded.tickets)}장에 ${formatWon(refunded.refundAmount)}을 환급했습니다`);
  });

  return (
    <>
      <TextField
        size="medium"
        type="time"
        label="실제 시작"
        helper={
          actualStart
            ? `${minutesBetween(startsAt, actualStart)}분 늦게 시작했습니다${refundable ? "" : ". 30분 이상 늦었을 때만 환급합니다"}`
            : `예정 시작 ${formatTime(startsAt)}`
        }
        value={startedTime}
        onChange={(event) => setStartedTime(event.target.value)}
        error={fieldErrors.actualStart}
      />
      <FactBox>
        <SummaryRow label="입장한 표">{formatNumber(tickets)}장</SummaryRow>
        <RefundLines lines={refundLines} />
        <SummaryRow label="환급 합계">
          <strong>{formatWon(refundAmount)}</strong>
        </SummaryRow>
      </FactBox>
      <FormError error={formError} />
      <ConfirmedButton
        label={tickets === 0 ? "입장한 표가 없습니다" : `${formatWon(refundAmount)} 대신 환급`}
        title={`${formatNumber(tickets)}장에 ${formatWon(refundAmount)}을 환급할까요?`}
        pending={pending}
        disabled={!refundable || tickets === 0}
        onConfirm={() => actualStart && submit(actualStart)}
      >
        주최자의 정산에서 뺍니다. 회차마다 한 번만 할 수 있고 되돌릴 수 없습니다.
      </ConfirmedButton>
    </>
  );
}

type SessionSelectProps = { sessions: EventReports["sessions"]; value: number; onChange: (sessionId: number) => void };

function SessionSelect({ sessions, value, onChange }: SessionSelectProps) {
  return (
    <Select
      size="medium"
      label="회차"
      options={sessions.map((session) => ({ value: String(session.sessionId), label: formatSession(session) }))}
      value={String(value)}
      onChange={(event) => onChange(Number(event.target.value))}
    />
  );
}
