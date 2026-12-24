"use client";

import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { eventPartKey } from "@/shared/event/organizerEventApi";
import { Card } from "@/shared/layout/Card";
import { QueryView } from "@/shared/layout/QueryView";
import { formatTime } from "@/shared/lib/koreanTime";
import { formatNumber } from "@/shared/lib/money";
import { formatSession } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { bookingStatusPage } from "@/shared/navigation/organizerPages";
import { Banner } from "@/shared/ui/Banner";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { FormError } from "@/shared/ui/FormError";
import { TextField } from "@/shared/ui/TextField";
import { CauseFields, ORGANIZER_CAUSE } from "./CauseFields";
import { getInterruption, interruptPerformance, type Cause, type Interruption, type SessionPath } from "./eventChangeApi";
import { EventChangePage } from "./EventChangePage";
import { minutesBetween, momentAfter } from "@/shared/lib/performanceTime";
import { RefundSummary } from "./RefundSummary";
import { useFinishChange } from "./useFinishChange";

/** 공연 중단 — 절반도 못 하고 멈췄으면 그 회차 표를 모두 환불한다 */
export function InterruptionScreen({ path }: { path: SessionPath }) {
  const interruption = useQuery({
    queryKey: [...eventPartKey(path, "changes"), "interruption", path.sessionId],
    queryFn: () => getInterruption(path),
    refetchOnMount: "always",
  });
  const session = interruption.data && formatSession(interruption.data);

  return (
    <EventChangePage path={path} title="공연 중단" session={session} description={session && `${session} 회차`}>
      <QueryView query={interruption}>{(loaded) => <InterruptionForm path={path} interruption={loaded} />}</QueryView>
    </EventChangePage>
  );
}

function InterruptionForm({ path, interruption }: { path: SessionPath; interruption: Interruption }) {
  const { startedAt, endsAt, refundableUntil, impact } = interruption;
  const finish = useFinishChange(path);
  const [stoppedTime, setStoppedTime] = useState("");
  const [cause, setCause] = useState<Cause>(ORGANIZER_CAUSE);
  const [explanation, setExplanation] = useState("");
  const [confirming, setConfirming] = useState(false);
  const stoppedAt = momentAfter(startedAt, stoppedTime);
  const refundable = !!stoppedAt && Date.parse(stoppedAt) <= Date.parse(refundableUntil);
  const explained = cause === ORGANIZER_CAUSE || explanation.trim() !== "";
  const { submit, pending, fieldErrors, formError } = useSubmit(async (at: string) => {
    setConfirming(false);
    await interruptPerformance(path, { stoppedAt: at, cause, explanation: cause === ORGANIZER_CAUSE ? null : explanation.trim() });
    finish("공연 중단을 처리했습니다");
  });

  return (
    <Card>
      <div className="grid items-start gap-md md:grid-cols-2">
        <TextField size="medium" label="시작 · 종료 예정" value={`${formatTime(startedAt)} – ${formatTime(endsAt)}`} disabled readOnly />
        <TextField
          size="medium"
          type="time"
          label="멈춘 시각"
          value={stoppedTime}
          onChange={(event) => setStoppedTime(event.target.value)}
          error={fieldErrors.stoppedAt}
        />
      </div>
      {stoppedAt && (
        <Banner
          tone={refundable ? "warning" : "neutral"}
          title={`${minutesBetween(startedAt, endsAt)}분 중 ${minutesBetween(startedAt, stoppedAt)}분 공연했습니다`}
        >
          {refundable ? "절반 이하라 이 회차 표를 모두 환불합니다." : "절반 넘게 공연해 환불 대상이 아닙니다."}
        </Banner>
      )}
      <CauseFields
        cause={cause}
        onCauseChange={setCause}
        explanation={explanation}
        onExplanationChange={setExplanation}
        error={fieldErrors.explanation}
      />
      <RefundSummary impact={impact} cause={cause} detailed />
      <FormError error={formError} />
      <div className="flex justify-end gap-xs">
        <ButtonLink href={bookingStatusPage(path.organizerId, path.eventId)} variant="secondary" size="medium">
          취소
        </ButtonLink>
        <Button variant="danger" size="medium" pending={pending} disabled={!refundable || !explained} onClick={() => setConfirming(true)}>
          {formatNumber(impact.tickets)}장 환불
        </Button>
      </div>
      <Dialog
        open={confirming}
        title={`${formatNumber(impact.tickets)}장을 모두 환불할까요?`}
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              돌아가기
            </Button>
            <Button variant="danger" size="medium" onClick={() => stoppedAt && submit(stoppedAt)}>
              환불하기
            </Button>
          </>
        }
      >
        예매자 {formatNumber(impact.bookers)}명에게 바로 알리고 환불합니다. 되돌릴 수 없습니다.
      </Dialog>
    </Card>
  );
}
