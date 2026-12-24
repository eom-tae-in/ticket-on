"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { deductionBasisOf } from "@/shared/ticket/refundBasis";
import { sessionsText } from "@/shared/ticket/ticketSessions";
import { Button } from "@/shared/ui/Button";
import { CheckboxField } from "@/shared/ui/CheckboxField";
import { FormError } from "@/shared/ui/FormError";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { bookingStepHref, firstStepOf } from "./bookingTarget";
import type { BookingChangeForm } from "./loadBooking";
import { startSeatHold } from "./seatHoldApi";
import { SessionDates, SessionOptions } from "./SessionChoice";
import { daysOf, onlyChoice } from "./sessionStates";

/** 좌석 · 회차 변경의 시작 — 바꿀 티켓과 새 회차를 고른다. 자리는 다음 화면에서 고른다 (docs/08 "예매 변경") */
export function ChangeStartScreen({ form, event }: { form: BookingChangeForm; event: PublicEvent }) {
  const router = useRouter();
  const changeable = form.tickets.filter((ticket) => ticket.refund);
  const [chosen, setChosen] = useState<readonly number[]>(changeable.length === 1 ? [changeable[0].ticketId] : []);
  const days = daysOf(form.sessions);
  // 자리만 바꾸는 사람이 많아 지금 회차의 날짜부터 보인다
  const currentDate = form.tickets[0]?.sessions[0]?.date;
  const [date, setDate] = useState(() => (days.find((day) => day.date === currentDate && !day.unavailable) ?? days.find((day) => !day.unavailable))?.date);
  const [chosenSession, setChosenSession] = useState<{ date: string; sessionId: number }>();
  const sessionId = date === undefined ? undefined : chosenSession?.date === date ? chosenSession.sessionId : onlyChoice(form.sessions, date);

  const seated = event.zones.some((zone) => zone.kind === "DESIGNATED");
  const { submit, pending, formError } = useSubmit(async (newSessionId: number) => {
    const target = {
      publicAddress: form.publicAddress,
      sessionIds: [newSessionId],
      change: { bookingId: form.bookingId, ticketIds: form.tickets.map((ticket) => ticket.ticketId).filter((id) => chosen.includes(id)) },
    };
    // 바꿀 수 없으면 여기서 막힌다. 다음 화면은 같은 선점을 이어받는다
    await startSeatHold(target);
    router.push(bookingStepHref(firstStepOf(event), target));
  });

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="좌석·회차 변경" backHref={MY_TICKETS_HREF} />
      <div className="flex flex-1 flex-col gap-xl pt-md pb-xl">
        <div className="flex flex-col gap-xs px-lg">
          <p className="text-body-small text-text-secondary">
            {form.eventTitle} · 예매번호 {form.bookingNumber}
          </p>
          <fieldset>
            <legend className="text-heading-small text-text-primary">바꿀 티켓을 고르세요</legend>
            {form.tickets.map(({ ticketId, label, sessions, refund, refusalMessage }) => (
              <CheckboxField
                key={ticketId}
                label={refund ? `${label} · ${formatWon(refund.paidAmount)}` : label}
                description={
                  refund
                    ? `${sessionsText(sessions)} · 지금 취소하면 ${formatWon(refund.refundAmount)} 환불 (${deductionBasisOf(refund)})`
                    : `${sessionsText(sessions)} · ${refusalMessage}`
                }
                disabled={!refund}
                checked={chosen.includes(ticketId)}
                onChange={(changed) => setChosen(changed.target.checked ? [...chosen, ticketId] : chosen.filter((id) => id !== ticketId))}
              />
            ))}
          </fieldset>
        </div>
        {changeable.length > 0 &&
          (date ? (
            <>
              <SessionDates days={days} date={date} onChange={setDate} />
              <SessionOptions
                sessions={form.sessions}
                date={date}
                unit={seated ? "석" : "장"}
                chosenId={sessionId}
                onChange={(id) => setChosenSession({ date, sessionId: id })}
              />
            </>
          ) : (
            <p className="px-lg text-body-medium text-text-secondary">지금 바꿀 수 있는 회차가 없습니다.</p>
          ))}
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
        <FormError error={formError} />
        <p className="text-caption text-text-secondary">변경을 확정할 때까지 지금 자리는 그대로 있습니다.</p>
        <Button
          fullWidth
          disabled={chosen.length === 0 || sessionId === undefined}
          pending={pending}
          onClick={() => sessionId !== undefined && submit(sessionId)}
        >
          {chosen.length > 0 ? `새 ${seated ? "좌석" : "티켓"} ${chosen.length}${seated ? "석" : "장"} 고르기` : "바꿀 티켓을 골라 주세요"}
        </Button>
      </div>
    </main>
  );
}
