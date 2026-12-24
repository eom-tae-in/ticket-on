"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { eventPartKey } from "@/shared/event/organizerEventApi";
import { RefundLines } from "@/shared/event/RefundLines";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDayWeekday, formatTime } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { TextField } from "@/shared/ui/TextField";
import { getDelay, refundDelay, type Delay, type SessionPath } from "./eventChangeApi";
import { EventChangePage } from "./EventChangePage";
import { minutesBetween, momentAfter } from "@/shared/lib/performanceTime";
import { useFinishChange } from "./useFinishChange";

/** 공연 지연 — 30분 넘게 늦게 시작했으면 들어온 분에게 10%를 돌려준다 */
export function DelayScreen({ path }: { path: SessionPath }) {
  const delay = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "delay", path.sessionId],
    queryFn: () => getDelay(path),
    refetchOnMount: "always",
  });
  const session = delay.data && formatSession(delay.data);

  return (
    <EventChangePage path={path} title="공연 지연 처리" session={session} description={session && `${session} 회차`}>
      <QueryView query={delay}>{(loaded) => <DelayForm path={path} delay={loaded} />}</QueryView>
    </EventChangePage>
  );
}

function DelayForm({ path, delay }: { path: SessionPath; delay: Delay }) {
  const { startsAt, refundableFrom, closesAt, tickets, absentTickets, refundLines, refundAmount } = delay;
  const finish = useFinishChange(path);
  const [startedTime, setStartedTime] = useState("");
  const [confirming, setConfirming] = useState(false);
  const actualStart = momentAfter(startsAt, startedTime);
  const refundable = !!actualStart && Date.parse(actualStart) >= Date.parse(refundableFrom);
  const { submit, pending, fieldErrors, formError } = useSubmit(async (at: string) => {
    setConfirming(false);
    const refunded = await refundDelay(path, at);
    finish(`${formatNumber(refunded.tickets)}장에 ${formatWon(refunded.refundAmount)}을 환급했습니다`);
  });

  return (
    <Card>
      <div className="grid items-start gap-md md:grid-cols-2">
        <TextField size="medium" label="예정 시작" value={formatTime(startsAt)} disabled readOnly />
        <TextField
          size="medium"
          type="time"
          label="실제 시작"
          value={startedTime}
          onChange={(event) => setStartedTime(event.target.value)}
          error={fieldErrors.actualStart}
        />
      </div>
      {actualStart && (
        <Banner
          tone={refundable ? "warning" : "neutral"}
          title={`${minutesBetween(startsAt, actualStart)}분 늦게 시작했습니다 — 환급 대상${refundable ? "입니다" : "이 아닙니다"}`}
        >
          {refundable ? "들어온 분에게 티켓값의 10%를 돌려줍니다." : "30분 이상 늦었을 때만 환급합니다."}
        </Banner>
      )}
      <dl className="flex flex-col gap-2xs rounded-lg bg-bg-subtle p-md text-text-primary">
        <SummaryRow label="대상 (그 회차에 입장한 표)">{formatNumber(tickets)}장</SummaryRow>
        <RefundLines lines={refundLines} />
        <SummaryRow label="환급 합계 (정산에서 뺌)">
          <strong>{formatWon(refundAmount)}</strong>
        </SummaryRow>
      </dl>
      <p className="text-body-small text-text-secondary">
        {absentTickets > 0 && `오지 않은 ${formatNumber(absentTickets)}장은 대상이 아닙니다. `}
        결제 수단으로 돌려주고, 결제 내역에 &lsquo;공연 지연 환급&rsquo;이 한 줄 남습니다.
      </p>
      <FormError error={formError} />
      <Button size="medium" fullWidth pending={pending} disabled={!refundable || tickets === 0} onClick={() => setConfirming(true)}>
        {tickets === 0 ? "입장한 표가 없습니다" : `${formatNumber(tickets)}장에 ${formatWon(refundAmount)} 환급`}
      </Button>
      {closesAt && (
        <p className="text-caption text-text-secondary">
          {formatMonthDayWeekday(closesAt)} {formatTime(closesAt)}까지, 그 전에 정산이 끝나면 그때까지 처리할 수 있습니다.
        </p>
      )}
      <Dialog
        open={confirming}
        title={`${formatNumber(tickets)}장에 ${formatWon(refundAmount)}을 환급할까요?`}
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              돌아가기
            </Button>
            <Button size="medium" onClick={() => actualStart && submit(actualStart)}>
              환급하기
            </Button>
          </>
        }
      >
        회차마다 한 번만 할 수 있고 되돌릴 수 없습니다.
      </Dialog>
    </Card>
  );
}
