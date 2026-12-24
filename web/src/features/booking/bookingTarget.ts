import type { PublicEvent } from "@/shared/event/loadEvent";
import { eventBookingHref } from "@/shared/event/eventPages";
import { bookingChangeHref } from "@/shared/navigation/bookingPages";
import { singleValue } from "@/shared/navigation/searchParams";

/** 무엇을 예매하는지 — 행사와 고른 회차. 묶음권이면 날짜마다 회차가 하나씩이다 */
export type BookingTarget = {
  publicAddress: string;
  sessionIds: number[];
  bundleProductId?: number;
  /** 가진 티켓을 바꾸는 중이면 어느 예매 건의 어느 티켓인지 */
  change?: { bookingId: number; ticketIds: number[] };
};

export type BookingStep = "seats" | "quantity" | "payment";

/** 회차를 고른 다음 단계의 주소. 고른 것이 주소에 남아 새로 고쳐도 이어진다. 변경이면 결제 대신 계산 확인 화면으로 간다 */
export function bookingStepHref(step: BookingStep, { publicAddress, sessionIds, bundleProductId, change }: BookingTarget): string {
  const params = new URLSearchParams({ sessions: sessionIds.join("-") });
  if (bundleProductId) {
    params.set("bundle", String(bundleProductId));
  }
  if (change) {
    params.set("tickets", change.ticketIds.join("-"));
    if (step === "payment") {
      return `${bookingChangeHref(change.bookingId)}?${params}`;
    }
    params.set("change", String(change.bookingId));
  }
  return `${eventBookingHref(publicAddress)}/${step}?${params}`;
}

/** 회차부터 다시 고르는 화면의 주소 */
export function bookingStartHref({ publicAddress, change }: BookingTarget): string {
  return change ? bookingChangeHref(change.bookingId) : eventBookingHref(publicAddress);
}

/** 고를 수 있는 매수. 변경이면 바꿀 티켓 수와 같다 */
export function maxTicketsOf({ change }: BookingTarget, eventLimit: number): number {
  return change ? change.ticketIds.length : eventLimit;
}

/** 다음 단계로 갈 만큼 골랐는지. 변경은 바꿀 티켓 수만큼 모두 골라야 한다 */
export function choseEnough({ change }: BookingTarget, count: number): boolean {
  return change ? count === change.ticketIds.length : count > 0;
}

/** 주소 뒤에 붙은 값에서 읽는다. 이 행사의 회차가 아니면 undefined */
export function bookingTargetOf(event: PublicEvent, values: Record<string, string | string[] | undefined>): BookingTarget | undefined {
  const sessionIds = idsOf(values.sessions);
  const bundle = singleValue(values.bundle);
  const bundleProductId = bundle ? Number(bundle) : undefined;
  const changedBookingId = singleValue(values.change);
  const change = changedBookingId ? { bookingId: Number(changedBookingId), ticketIds: idsOf(values.tickets) } : undefined;
  const known =
    (change === undefined || [change.bookingId, ...change.ticketIds].every((id) => id > 0)) &&
    sessionIds.every((id) => event.sessions.some((session) => session.sessionId === id)) &&
    (bundleProductId === undefined || event.bundles.some((each) => each.bundleProductId === bundleProductId));
  return known ? { publicAddress: event.publicAddress, sessionIds, bundleProductId, change } : undefined;
}

/** 1-2 → [1, 2] */
function idsOf(value: string | string[] | undefined): number[] {
  return (singleValue(value) ?? "").split("-").map(Number);
}

/** 지정석을 고르는지, 매수만 고르는지. 묶음권에는 좌석이 없다 */
export function firstStepOf(event: PublicEvent, bundleProductId?: number): "seats" | "quantity" {
  return bundleProductId === undefined && event.zones.some((zone) => zone.kind === "DESIGNATED") ? "seats" : "quantity";
}
