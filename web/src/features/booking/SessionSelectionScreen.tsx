"use client";

import { useRouter } from "next/navigation";
import { Fragment, useState } from "react";
import { eventPageHref } from "@/shared/event/eventPages";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { formatDotPeriod, formatLongMonthDay, weekdayOf } from "@/shared/lib/koreanTime";
import { formatNumber, formatWon } from "@/shared/lib/money";
import { formatSessionTime } from "@/shared/lib/sessionTime";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { DateChip } from "@/shared/ui/DateChip";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { SessionOption } from "@/shared/ui/SessionOption";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { bookingStepHref, firstStepOf } from "./bookingTarget";
import { startSeatHold } from "./seatHoldApi";

type Session = PublicEvent["sessions"][number];

/** 회차 선택 — 날짜를 고르고 그날의 회차를 고른다. 묶음권이면 날짜마다 회차를 하나씩 고른다 */
export function SessionSelectionScreen({ event }: { event: PublicEvent }) {
  const router = useRouter();
  const days = daysOf(event.sessions);
  const bundles = event.bundles.filter((bundle) => bundle.startingPrice != null);
  const [bundleProductId, setBundleProductId] = useState<number>();
  const [date, setDate] = useState(() => (days.find((day) => !day.unavailable) ?? days[0])?.date);
  /** 날짜마다 고른 회차 */
  const [chosen, setChosen] = useState<Readonly<Record<string, number>>>({});
  const { submit, pending, formError } = useSubmit(async (sessionIds: number[]) => {
    const target = { publicAddress: event.publicAddress, sessionIds, bundleProductId };
    // 나이가 모자라거나 예매할 수 없으면 여기서 막힌다. 다음 화면은 같은 선점을 이어받는다
    await startSeatHold(target);
    router.push(bookingStepHref(firstStepOf(event, bundleProductId), target));
  });

  const bundle = bundles.find((each) => each.bundleProductId === bundleProductId);
  const chosenOn = (day: string) => chosen[day] ?? onlyChoice(event.sessions, day);
  const targetDates = bundle ? bundle.dates : date ? [date] : [];
  const sessionIds = targetDates.map(chosenOn).filter((id) => id !== undefined);
  const ready = targetDates.length > 0 && sessionIds.length === targetDates.length;
  const unit = event.zones.some((zone) => zone.kind === "DESIGNATED") ? "석" : "장";
  const choosesSeats = firstStepOf(event, bundleProductId) === "seats";

  return (
    <main className="mx-auto flex min-h-dvh w-full max-w-[480px] flex-col bg-bg-surface">
      <TopAppBar title="회차 선택" backHref={eventPageHref(event.publicAddress)} />
      <div className="flex flex-1 flex-col gap-xl pt-xs pb-xl">
        <p className="px-lg text-label-medium text-text-secondary">{event.title}</p>
        {bundles.length > 0 && (
          <fieldset className="px-lg">
            <legend className="text-heading-small text-text-primary">티켓 종류</legend>
            <RadioField
              name="product"
              label={event.sessionMode === "ALL_DAY" ? "1일권" : "한 회차"}
              description="날짜 하나를 고릅니다"
              checked={!bundle}
              onChange={() => setBundleProductId(undefined)}
            />
            {bundles.map((each) => (
              <RadioField
                key={each.bundleProductId}
                name="product"
                label={each.name}
                description={`${formatDotPeriod(each.dates[0], each.dates[each.dates.length - 1])} · ${each.discountRate}% 할인 · ${formatWon(each.startingPrice!)}부터`}
                checked={each === bundle}
                onChange={() => setBundleProductId(each.bundleProductId)}
              />
            ))}
          </fieldset>
        )}
        {!bundle && date && (
          <section aria-label="날짜" className="flex flex-col gap-sm">
            <h2 className="px-lg text-heading-small text-text-primary">{monthOf(date)}</h2>
            <div className="flex gap-xs overflow-x-auto px-lg py-2xs [scrollbar-width:none]">
              {days.map((day, index) => (
                <Fragment key={day.date}>
                  {/* 달이 바뀌는 자리를 알린다 */}
                  {index > 0 && monthOf(day.date) !== monthOf(days[index - 1].date) && (
                    <span aria-hidden className="flex shrink-0 items-center px-2xs text-label-small text-text-secondary">
                      {Number(day.date.slice(5, 7))}월
                    </span>
                  )}
                  <DateChip
                    weekday={weekdayOf(day.date)}
                    day={Number(day.date.slice(8))}
                    label={formatLongMonthDay(day.date)}
                    selected={day.date === date}
                    unavailable={day.unavailable}
                    onClick={() => setDate(day.date)}
                  />
                </Fragment>
              ))}
            </div>
          </section>
        )}
        {targetDates.map((day) => (
          <fieldset key={day} className="flex flex-col gap-xs px-md">
            <legend className="mb-xs px-2xs text-heading-small text-text-primary">{formatLongMonthDay(day)}</legend>
            {event.sessions
              .filter((session) => session.date === day)
              .map((session) => {
                const state = stateOf(session, unit);
                return (
                  <SessionOption
                    key={session.sessionId}
                    name={`session-${day}`}
                    time={formatSessionTime(session)}
                    performers={session.performers}
                    status={state.label}
                    urgent={session.badge === "ALMOST_SOLD_OUT"}
                    disabled={!state.selectable}
                    checked={chosenOn(day) === session.sessionId}
                    onChange={() => setChosen((current) => ({ ...current, [day]: session.sessionId }))}
                  />
                );
              })}
          </fieldset>
        ))}
        {event.minimumAge > 0 && (
          <div className="px-md">
            <Banner tone="neutral" title={`${event.minimumAge}세 이상 관람가`}>
              회차를 고르면 생년월일로 그날 나이를 확인합니다. 나이가 모자라면 {choosesSeats ? "좌석" : "매수"} 선택으로 넘어가지 않습니다.
            </Banner>
          </div>
        )}
      </div>
      <div className="sticky bottom-0 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
        <FormError error={formError} />
        <p className="text-caption text-text-secondary">
          {choosesSeats ? "좌석" : "매수"} 선택 화면에 들어가면 10분 동안 고를 수 있습니다. 이 화면에서는 시간이 흐르지 않습니다.
        </p>
        <Button fullWidth disabled={!ready} pending={pending} onClick={() => submit(sessionIds)}>
          {choosesSeats ? "좌석 선택" : "매수 선택"}
        </Button>
      </div>
    </main>
  );
}

function stateOf({ status, badge, remaining }: Session, unit = "석"): { label: string; selectable: boolean } {
  if (status === "CANCELLED") {
    return { label: "취소된 회차", selectable: false };
  }
  if (status !== "ON_SALE") {
    return { label: "예매 마감", selectable: false };
  }
  return badge === "SOLD_OUT" ? { label: "매진", selectable: false } : { label: `잔여 ${formatNumber(remaining ?? 0)}${unit}`, selectable: true };
}

/** 그날 고를 수 있는 회차가 하나뿐이면 그것 */
function onlyChoice(sessions: Session[], date: string): number | undefined {
  const selectable = sessions.filter((session) => session.date === date && stateOf(session).selectable);
  return selectable.length === 1 ? selectable[0].sessionId : undefined;
}

/** 회차가 있는 날. 이미 끝난 날은 뺀다 */
function daysOf(sessions: Session[]): { date: string; unavailable?: string }[] {
  const upcoming = sessions.filter((session) => session.status !== "ENDED");
  return [...new Set(upcoming.map((session) => session.date))].map((date) => {
    const onDate = upcoming.filter((session) => session.date === date);
    if (onDate.some((session) => stateOf(session).selectable)) {
      return { date };
    }
    return { date, unavailable: onDate.some((session) => session.badge === "SOLD_OUT") ? "매진" : "마감" };
  });
}

function monthOf(date: string): string {
  return `${Number(date.slice(0, 4))}년 ${Number(date.slice(5, 7))}월`;
}
