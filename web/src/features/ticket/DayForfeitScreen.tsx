"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CalendarX } from "lucide-react";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { QueryView } from "@/shared/layout/QueryView";
import { formatMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { MY_TICKETS_HREF } from "@/shared/navigation/bookingPages";
import { sessionText, sessionsText } from "@/shared/ticket/ticketSessions";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { Dialog } from "@/shared/ui/Dialog";
import { EmptyState } from "@/shared/ui/EmptyState";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { RadioGroup } from "@/shared/ui/RadioGroup";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { useToast } from "@/shared/ui/Toast";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { BOOKING_HISTORY_KEY, forfeitDay, getDayForfeitForm, type DayForfeitForm, type ForfeitableDay } from "./ticketApi";

/** 묶음권 · 그날 포기 — 출연자가 바뀐 날만 돌려받는다 (docs/04 "묶음권은 바뀐 날만 포기합니다") */
export function DayForfeitScreen({ ticketId }: { ticketId: number }) {
  const query = useQuery({ queryKey: ["day-forfeit", ticketId], queryFn: () => getDayForfeitForm(ticketId) });
  const [sessionId, setSessionId] = useState<number>();
  const days = query.data?.days ?? [];
  const day = days.length === 1 ? days[0] : days.find((each) => each.sessionId === sessionId);

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title={day ? `${formatMonthDay(day.session.date)} 포기` : "하루 포기"} backHref={MY_TICKETS_HREF} />
      <QueryView query={query}>
        {(form) =>
          form.days.length === 0 ? (
            <EmptyState icon={CalendarX} title="포기할 수 있는 날이 없습니다" description="출연자가 바뀐 날에 입장하기 전까지만 포기할 수 있습니다." />
          ) : (
            <>
              {form.days.length > 1 && (
                <div className="px-lg pt-md">
                  <RadioGroup label="포기할 날" stacked>
                    {form.days.map((each) => (
                      <RadioField
                        key={each.sessionId}
                        name="day"
                        label={sessionText(each.session)}
                        description={each.changes.join(", ")}
                        checked={each.sessionId === sessionId}
                        onChange={() => setSessionId(each.sessionId)}
                      />
                    ))}
                  </RadioGroup>
                </div>
              )}
              {day && <ForfeitContent form={form} day={day} />}
            </>
          )
        }
      </QueryView>
    </main>
  );
}

function ForfeitContent({ form, day }: { form: DayForfeitForm; day: ForfeitableDay }) {
  const router = useRouter();
  const client = useQueryClient();
  const showToast = useToast();
  const [confirming, setConfirming] = useState(false);
  const date = formatMonthDay(day.session.date);
  const returnAmount = day.refundAmount + day.compensation;
  const otherDates = [...new Set(form.sessions.filter((each) => each.date !== day.session.date && !each.forfeited && !each.cancelled).map((each) => each.date))];

  const { submit, pending, formError } = useSubmit(async () => {
    setConfirming(false);
    await forfeitDay(form.ticketId, day.sessionId);
    client.removeQueries({ queryKey: ["day-forfeit", form.ticketId] });
    await client.invalidateQueries({ queryKey: BOOKING_HISTORY_KEY });
    showToast(`${date}을 포기했습니다. ${formatWon(returnAmount)}을 돌려드립니다.`, "success");
    router.replace(MY_TICKETS_HREF);
  });

  return (
    <>
      <div className="flex flex-1 flex-col gap-md px-lg pt-md pb-xl">
        <Banner title={`${formatMonthDayWeekday(day.session.date)} 출연자가 바뀌었습니다`}>
          <p>{day.changes.join(", ")}</p>
          <p>
            이날만 포기하면 그날 몫을 돌려드리고 10%를 배상합니다.
            {otherDates.length > 0 && ` ${otherDates.map(formatMonthDay).join("·")}은 그대로 들어갈 수 있습니다.`}
          </p>
        </Banner>
        <div className="flex flex-col gap-2xs rounded-lg bg-bg-subtle p-md">
          <h2 className="text-heading-small text-text-primary">{[form.bundleName, form.label].filter(Boolean).join(" · ")}</h2>
          <p className="text-body-small text-text-secondary">
            {sessionsText(form.sessions)} · {form.eventTitle}
          </p>
        </div>
        <dl className="flex flex-col gap-xs rounded-lg border border-border-default p-md">
          <SummaryRow label={`결제 금액${discountTextOf(form)}`}>{formatWon(form.paidAmount)}</SummaryRow>
          <SummaryRow label={`${date} 몫 (${formatNumber(form.paidAmount)} × ${formatNumber(day.dayPrice)} ÷ ${formatNumber(day.dayPriceTotal)})`}>
            {formatWon(day.refundAmount)}
          </SummaryRow>
          <SummaryRow label="배상 (10%)">+{formatWon(day.compensation)}</SummaryRow>
          <div className="flex items-center justify-between border-t border-border-default pt-sm">
            <dt className="text-heading-small text-text-primary">환불 예정</dt>
            <dd className="text-heading-medium text-text-primary">{formatWon(returnAmount)}</dd>
          </div>
        </dl>
        <p className="text-caption text-text-secondary">
          {form.discountAmount > 0 && "할인받은 만큼 줄어든 실제 결제 금액으로 나눕니다. "}
          포기한 날 QR을 찍으면 &ldquo;환불받은 날짜입니다&rdquo;로 막힙니다.
        </p>
        <Banner tone="warning" title={`${date} 입장 전까지 포기할 수 있습니다.`} />
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
        <FormError error={formError} />
        <Button variant="danger" fullWidth pending={pending} onClick={() => setConfirming(true)}>
          {date} 포기 · {formatWon(returnAmount)} 환불
        </Button>
      </div>
      <Dialog
        open={confirming}
        title={`${date}을 포기하시겠습니까?`}
        onClose={() => setConfirming(false)}
        actions={
          <>
            <Button variant="secondary" size="medium" onClick={() => setConfirming(false)}>
              돌아가기
            </Button>
            <Button variant="danger" size="medium" onClick={() => submit()}>
              환불받기
            </Button>
          </>
        }
      >
        {formatWon(returnAmount)}을 돌려드립니다. 포기한 날은 다시 살릴 수 없습니다.
      </Dialog>
    </>
  );
}

/** " (쿠폰 5,000원 적용)" */
function discountTextOf({ discountKind, discountAmount }: DayForfeitForm): string {
  if (discountKind === "NONE" || discountAmount === 0) {
    return "";
  }
  return ` (${discountKind === "COUPON" ? "쿠폰" : "조기예매"} ${formatWon(discountAmount)} 적용)`;
}
