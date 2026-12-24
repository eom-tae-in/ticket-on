"use client";

import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { formatWon } from "@/shared/lib/money";
import { Button, ButtonLink } from "@/shared/ui/Button";
import { QuantityStepper } from "@/shared/ui/QuantityStepper";
import { RadioField } from "@/shared/ui/RadioField";
import { SummaryRow } from "@/shared/ui/SummaryRow";
import { bookingStepHref, choseEnough, maxTicketsOf, type BookingTarget } from "./bookingTarget";
import { chooseQuantity, getSeatSelection, type SeatHold, type ZoneChoice } from "./seatHoldApi";
import { SeatHoldFrame } from "./SeatHoldFrame";
import { sessionLabelOf } from "./sessionLabel";
import { ticketGroupsOf } from "./ticketGroups";
import { useSeatHold } from "./useSeatHold";

const REFRESH_MILLISECONDS = 5000;
/** 남은 자리가 이보다 적으면 매수를 고르기 전에 알린다 */
const FEW_REMAINING = 10;

type ScreenProps = { event: PublicEvent; target: BookingTarget };

/** 매수 선택 — 좌석이 없는 구역과 묶음권. 매수를 바꾸는 즉시 자리를 잡는다 */
export function QuantityScreen({ event, target }: ScreenProps) {
  const seatHold = useSeatHold(target);
  return (
    <SeatHoldFrame
      title="티켓 선택"
      target={target}
      seatHold={seatHold}
      caption={sessionLabelOf(event, target)}
      cancelLabel="담지 않기"
    >
      {(hold) => <QuantityContent key={hold.holdId} event={event} hold={hold} target={target} seatHold={seatHold} />}
    </SeatHoldFrame>
  );
}

type ContentProps = ScreenProps & { hold: SeatHold; seatHold: ReturnType<typeof useSeatHold> };

function QuantityContent({ event, hold, target, seatHold: { change, noticeLoss, lostMessage } }: ContentProps) {
  const bundle = event.bundles.find((each) => each.bundleProductId === target.bundleProductId);
  const [zoneId, setZoneId] = useState(hold.tickets[0]?.zoneId);
  /** 답을 기다리는 매수. 답이 오기 전에 화면에 먼저 보인다 */
  const [pending, setPending] = useState<{ zoneId: number; count: number }>();

  const query = useQuery({
    queryKey: ["seat-selection", hold.holdId],
    queryFn: () => getSeatSelection(hold.holdId),
    refetchInterval: REFRESH_MILLISECONDS,
    enabled: lostMessage === undefined,
  });
  useEffect(() => {
    noticeLoss(query.error);
  }, [query.error, noticeLoss]);

  const heldCountOf = (zone: ZoneChoice) => hold.tickets.filter((ticket) => ticket.zoneId === zone.zoneId).length;
  const count = pending?.count ?? hold.tickets.length;
  const maxTickets = maxTicketsOf(target, hold.maxTickets);
  const enough = choseEnough(target, count);

  function choose(zone: ZoneChoice, nextCount: number) {
    const request = { zoneId: zone.zoneId, count: nextCount };
    setZoneId(zone.zoneId);
    setPending(request);
    change({
      send: async (holdId) => {
        const next = await chooseQuantity(holdId, zone.zoneId, nextCount);
        // 남은 자리에서 내 몫이 빠진 뒤에 함께 바꾼다. 따로 바꾸면 그사이 내 몫을 두 번 센다
        await query.refetch();
        return next;
      },
      onError: () => query.refetch(),
      onSettled: () => setPending((current) => (current === request ? undefined : current)),
    });
  }

  return (
    <QueryView query={query}>
      {(selection) => {
        const zones = selection.zones.filter((zone) => zone.kind === "QUANTITY");
        const selectedZoneId = zoneId ?? (zones.length === 1 ? zones[0].zoneId : undefined);
        return (
          <>
            <div className="flex flex-1 flex-col gap-sm bg-bg-surface px-lg pt-sm pb-xl">
              <h2 className="text-heading-small text-text-secondary">
                {event.title}
                {bundle && ` · ${bundle.name}`}
              </h2>
              <fieldset className="flex flex-col gap-sm">
                <legend className="sr-only">구역</legend>
                {zones.map((zone) => {
                  // 내가 잡은 만큼은 남은 자리에서 이미 빠져 있다
                  const available = (zone.remaining ?? 0) + heldCountOf(zone);
                  return (
                    <ZoneCard
                      key={zone.zoneId}
                      zone={zone}
                      description={bundle ? `${bundle.dates.length}일 모두 입장 · 하루씩 살 때보다 ${bundle.discountRate}% 할인` : undefined}
                      available={available}
                      selected={zone.zoneId === selectedZoneId}
                      count={zone.zoneId === selectedZoneId ? count : 0}
                      max={Math.min(maxTickets, available)}
                      maxTickets={maxTickets}
                      onSelect={() => choose(zone, Math.min(target.change ? maxTickets : Math.max(1, count), available))}
                      onCountChange={(next) => choose(zone, next)}
                    />
                  );
                })}
              </fieldset>
              {hold.tickets.length > 0 && (
                <dl className="flex flex-col gap-xs rounded-md bg-bg-subtle p-md">
                  {ticketGroupsOf(hold.tickets, zones).map(({ key, zone, price, regularPrice, count: groupCount }) => (
                    <SummaryRow
                      key={key}
                      label={`${bundle ? `${bundle.name} ` : ""}${zone.name} × ${groupCount}${price < regularPrice ? " (조기예매)" : ""}`}
                    >
                      {formatWon(price * groupCount)}
                    </SummaryRow>
                  ))}
                  <div className="flex items-center justify-between border-t border-border-default pt-sm">
                    <dt className="text-heading-small text-text-primary">합계</dt>
                    <dd className="text-heading-medium text-text-primary">{formatWon(hold.totalPrice)}</dd>
                  </div>
                </dl>
              )}
              {!target.change && (
                <p className="text-body-small text-text-secondary">
                  조기예매와 쿠폰은 함께 쓸 수 없고, 결제할 때 더 유리한 하나가 자동으로 적용됩니다.
                </p>
              )}
            </div>
            <div className="sticky bottom-0 z-10 flex flex-col gap-xs border-t border-border-subtle bg-bg-surface px-lg pt-sm pb-xl">
              <p className="text-caption text-text-secondary">
                {target.change ? `바꿀 티켓 ${maxTickets}장만큼 골라 주세요` : `한 번에 최대 ${maxTickets}매${bundle ? " · 묶음권은 장 수로 셉니다" : ""}`}
              </p>
              {enough && !pending && !hold.awaitsRegularPriceConfirmation ? (
                <ButtonLink href={bookingStepHref("payment", target)} fullWidth>
                  다음 ({count}매)
                </ButtonLink>
              ) : (
                <Button fullWidth disabled={!enough} pending={enough}>
                  다음{count > 0 && ` (${count}매)`}
                </Button>
              )}
            </div>
          </>
        );
      }}
    </QueryView>
  );
}

type ZoneCardProps = {
  zone: ZoneChoice;
  description?: string;
  /** 내가 고를 수 있는 자리 */
  available: number;
  selected: boolean;
  count: number;
  max: number;
  maxTickets: number;
  onSelect: () => void;
  onCountChange: (count: number) => void;
};

function ZoneCard({ zone, description, available, selected, count, max, maxTickets, onSelect, onCountChange }: ZoneCardProps) {
  const soldOut = available === 0;
  const short = !soldOut && (available <= FEW_REMAINING || available < maxTickets);
  return (
    <div
      className={classNames(
        "flex flex-col gap-2xs rounded-md border px-md pb-md",
        selected && !soldOut ? "border-border-brand bg-bg-brand-subtle ring-1 ring-border-brand" : "border-border-default bg-bg-surface",
      )}
    >
      <RadioField
        name="zone"
        label={zone.name}
        description={soldOut ? "매진" : description}
        emphasized
        disabled={soldOut}
        checked={selected && !soldOut}
        onChange={onSelect}
      />
      <p className="flex flex-wrap items-baseline gap-x-xs text-heading-small text-text-primary">
        {zone.currentPrice < zone.regularPrice && (
          <>
            <s className="text-body-small text-text-tertiary">{formatWon(zone.regularPrice)}</s>
            <span>조기예매</span>
          </>
        )}
        {formatWon(zone.currentPrice)}
      </p>
      {short && (
        <p className="text-body-small text-text-warning">
          {available < maxTickets ? `남은 자리가 ${available}장이라 그만큼만 고를 수 있습니다.` : `${available}장 남았습니다.`}
        </p>
      )}
      {selected && !soldOut && (
        <div className="flex items-center justify-between pt-xs">
          <span className="text-label-medium text-text-primary">매수</span>
          <QuantityStepper label={`${zone.name} 매수`} value={count} max={max} onChange={onCountChange} />
        </div>
      )}
    </div>
  );
}
