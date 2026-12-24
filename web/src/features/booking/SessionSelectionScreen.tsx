"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { eventPageHref } from "@/shared/event/eventPages";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { formatDotPeriod } from "@/shared/lib/koreanTime";
import { formatWon } from "@/shared/lib/money";
import { useSubmit } from "@/shared/lib/useSubmit";
import { Banner } from "@/shared/ui/Banner";
import { Button } from "@/shared/ui/Button";
import { FormError } from "@/shared/ui/FormError";
import { RadioField } from "@/shared/ui/RadioField";
import { TopAppBar } from "@/shared/ui/TopAppBar";
import { bookingStepHref, firstStepOf } from "./bookingTarget";
import { startSeatHold } from "./seatHoldApi";
import { SessionDates, SessionOptions } from "./SessionChoice";
import { daysOf, onlyChoice } from "./sessionStates";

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
        {!bundle && date && <SessionDates days={days} date={date} onChange={setDate} />}
        {targetDates.map((day) => (
          <SessionOptions
            key={day}
            sessions={event.sessions}
            date={day}
            unit={unit}
            chosenId={chosenOn(day)}
            onChange={(sessionId) => setChosen((current) => ({ ...current, [day]: sessionId }))}
          />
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
