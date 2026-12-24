"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { ApiError } from "@/shared/api/ApiError";
import type { PublicEvent } from "@/shared/event/loadEvent";
import { QueryView } from "@/shared/layout/QueryView";
import { classNames } from "@/shared/lib/classNames";
import { formatWon } from "@/shared/lib/money";
import { Button, ButtonLink } from "@/shared/ui/Button";
import type { SeatState } from "@/shared/ui/Seat";
import { SelectionBar } from "@/shared/ui/SelectionBar";
import { useToast } from "@/shared/ui/Toast";
import { ZoneLegendItem } from "@/shared/ui/ZoneLegendItem";
import { bookingStepHref, choseEnough, maxTicketsOf, type BookingTarget } from "./bookingTarget";
import { getSeatSelection, holdSeat, releaseSeat, type SeatChoice, type SeatHold, type SeatSelection, type ZoneChoice } from "./seatHoldApi";
import { SeatHoldFrame } from "./SeatHoldFrame";
import { SeatMap } from "./SeatMap";
import { sessionLabelOf } from "./sessionLabel";
import { ticketGroupsOf } from "./ticketGroups";
import { useSeatHold } from "./useSeatHold";

/** 다른 관객이 고른 좌석을 이 간격으로 반영한다 */
const REFRESH_MILLISECONDS = 5000;
/** 다른 관객이 먼저 골랐거나 팔지 않게 된 좌석. 다음 새로 고침을 기다리지 않고 바로 회색으로 바꾼다 */
const UNAVAILABLE_CODES = ["SEAT_ALREADY_TAKEN", "SEAT_NOT_FOR_SALE"];

type ScreenProps = { event: PublicEvent; target: BookingTarget };

/** 좌석 선택 — 누르는 즉시 자리를 잡는다 */
export function SeatSelectionScreen({ event, target }: ScreenProps) {
  const seatHold = useSeatHold(target);
  return (
    <SeatHoldFrame
      title="좌석 선택"
      target={target}
      seatHold={seatHold}
      caption={sessionLabelOf(event, target)}
      cancelLabel="좌석 취소"
    >
      {(hold) => <SeatSelectionContent key={hold.holdId} hold={hold} target={target} seatHold={seatHold} />}
    </SeatHoldFrame>
  );
}

type ContentProps = { hold: SeatHold; target: BookingTarget; seatHold: ReturnType<typeof useSeatHold> };

function SeatSelectionContent({ hold, target, seatHold: { change, noticeLoss, lostMessage } }: ContentProps) {
  const client = useQueryClient();
  const showToast = useToast();
  const [zoneFilter, setZoneFilter] = useState<number>();
  /** 답을 기다리는 좌석 — 고르는 중이면 true, 놓는 중이면 false. 답이 오기 전에 화면에 먼저 보인다 */
  const [pending, setPending] = useState<ReadonlyMap<number, { selected: boolean }>>(new Map());

  const queryKey = ["seat-selection", hold.holdId];
  const query = useQuery({
    queryKey,
    queryFn: () => getSeatSelection(hold.holdId),
    refetchInterval: REFRESH_MILLISECONDS,
    enabled: lostMessage === undefined,
  });
  useEffect(() => {
    noticeLoss(query.error);
  }, [query.error, noticeLoss]);

  const heldSeatIds = new Set(hold.tickets.map((ticket) => ticket.seatId));
  const isSelected = (seatId: number) => pending.get(seatId)?.selected ?? heldSeatIds.has(seatId);
  const stateOf = (seat: SeatChoice): SeatState =>
    isSelected(seat.seatId) ? "selected" : seat.state === "UNAVAILABLE" ? "unavailable" : "available";
  const selectedCount =
    hold.tickets.filter((ticket) => ticket.seatId == null || isSelected(ticket.seatId)).length +
    [...pending].filter(([seatId, { selected }]) => selected && !heldSeatIds.has(seatId)).length;

  const maxTickets = maxTicketsOf(target, hold.maxTickets);
  const enough = choseEnough(target, selectedCount);

  function press(seat: SeatChoice) {
    const { seatId } = seat;
    const state = stateOf(seat);
    if (state === "unavailable") {
      return;
    }
    if (state === "available" && selectedCount >= maxTickets) {
      showToast(target.change ? `바꿀 티켓 ${maxTickets}장만큼만 고를 수 있습니다` : `한 번에 최대 ${maxTickets}매까지 고를 수 있습니다`);
      return;
    }
    const request = { selected: state === "available" };
    setPending((current) => new Map(current).set(seatId, request));
    change({
      send: (holdId) => (request.selected ? holdSeat(holdId, seatId) : releaseSeat(holdId, seatId)),
      onError: (error) => {
        if (error instanceof ApiError && UNAVAILABLE_CODES.includes(error.code)) {
          markUnavailable(seatId);
        }
      },
      onSettled: () =>
        setPending((current) => {
          // 그사이 같은 좌석을 다시 눌렀으면 나중 것의 답을 기다린다
          if (current.get(seatId) !== request) {
            return current;
          }
          const rest = new Map(current);
          rest.delete(seatId);
          return rest;
        }),
    });
  }

  async function markUnavailable(seatId: number) {
    // 누르기 전에 떠난 새로 고침의 답이 회색을 되돌리지 않게 한다
    await client.cancelQueries({ queryKey });
    client.setQueryData<SeatSelection>(
      queryKey,
      (current) =>
        current && {
          ...current,
          blocks: current.blocks.map((block) => ({
            ...block,
            seats: block.seats.map((seat) => (seat.seatId === seatId ? { ...seat, state: "UNAVAILABLE" } : seat)),
          })),
        },
    );
  }

  return (
    <QueryView query={query}>
      {(selection) => {
        const seatZones = selection.zones.filter((zone) => zone.kind === "DESIGNATED");
        const quantityZones = selection.zones.filter((zone) => zone.kind === "QUANTITY");
        const groups = ticketGroupsOf(hold.tickets, selection.zones);
        return (
          <>
            <div className="my-xs flex flex-1 flex-col rounded-lg border border-border-default bg-bg-surface">
              <SeatMap selection={selection} stateOf={stateOf} zoneFilter={zoneFilter} onPress={press} />
              <div role="group" aria-label="구역마다 보기" className="flex flex-wrap gap-x-lg border-t border-border-subtle px-lg py-2xs">
                {seatZones.map((zone) => (
                  <button
                    key={zone.zoneId}
                    type="button"
                    aria-pressed={zoneFilter === zone.zoneId}
                    onClick={() => setZoneFilter((current) => (current === zone.zoneId ? undefined : zone.zoneId))}
                    className={classNames(
                      "flex min-h-control-md items-center rounded-sm transition-opacity",
                      zoneFilter !== undefined && zoneFilter !== zone.zoneId && "opacity-50",
                    )}
                  >
                    <ZoneLegendItem color={zone.color} name={zone.name}>
                      <ZonePrice zone={zone} />
                    </ZoneLegendItem>
                  </button>
                ))}
              </div>
              {quantityZones.length > 0 && (
                <div className="flex items-center justify-between gap-md border-t border-border-subtle px-lg py-xs">
                  <p className="min-w-0 text-body-small text-text-secondary">
                    {quantityZones.map((zone) => zone.name).join(", ")}은 좌석 없이 매수만 고릅니다.
                  </p>
                  <ButtonLink href={bookingStepHref("quantity", target)} replace variant="secondary" size="medium">
                    매수 선택
                  </ButtonLink>
                </div>
              )}
            </div>
            <div className="sticky bottom-0 z-10">
              <SelectionBar
                title={selectedCount === 0 ? "좌석을 골라 주세요" : `선택한 좌석 ${selectedCount}${target.change ? ` / ${maxTickets}` : ""}석`}
                total={selectedCount > 0 ? formatWon(hold.totalPrice) : undefined}
                action={
                  enough && pending.size === 0 && !hold.awaitsRegularPriceConfirmation ? (
                    <ButtonLink href={bookingStepHref("payment", target)} fullWidth>
                      다음 ({selectedCount}석)
                    </ButtonLink>
                  ) : (
                    <Button fullWidth disabled={!enough} pending={enough}>
                      다음{selectedCount > 0 && ` (${selectedCount}석)`}
                    </Button>
                  )
                }
              >
                {groups.length > 0 ? (
                  <ul className="flex flex-col gap-2xs">
                    {groups.map(({ key, zone, price, count }) => (
                      <li key={key}>
                        <ZoneLegendItem color={zone.color} name={zone.name}>
                          {formatWon(price)} × {count}
                        </ZoneLegendItem>
                      </li>
                    ))}
                  </ul>
                ) : (
                  selectedCount === 0 && "배치도를 누르면 크게 보이고, 구역 이름을 누르면 그 구역 좌석만 보입니다."
                )}
              </SelectionBar>
            </div>
          </>
        );
      }}
    </QueryView>
  );
}

function ZonePrice({ zone: { regularPrice, currentPrice } }: { zone: ZoneChoice }) {
  return currentPrice < regularPrice ? (
    <>
      <s className="text-text-tertiary">{formatWon(regularPrice)}</s>
      <span className="text-text-brand">조기예매 {formatWon(currentPrice)}</span>
    </>
  ) : (
    formatWon(regularPrice)
  );
}
