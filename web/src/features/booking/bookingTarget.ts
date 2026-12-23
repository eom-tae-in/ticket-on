import type { PublicEvent } from "@/shared/event/loadEvent";
import { eventBookingHref } from "@/shared/event/eventPages";
import { singleValue } from "@/shared/navigation/searchParams";

/** 무엇을 예매하는지 — 행사와 고른 회차. 묶음권이면 날짜마다 회차가 하나씩이다 */
export type BookingTarget = {
  publicAddress: string;
  sessionIds: number[];
  bundleProductId?: number;
};

export type BookingStep = "seats" | "quantity" | "payment";

/** 회차를 고른 다음 단계의 주소. 고른 것이 주소에 남아 새로 고쳐도 이어진다 */
export function bookingStepHref(step: BookingStep, { publicAddress, sessionIds, bundleProductId }: BookingTarget): string {
  const params = new URLSearchParams({ sessions: sessionIds.join("-") });
  if (bundleProductId) {
    params.set("bundle", String(bundleProductId));
  }
  return `${eventBookingHref(publicAddress)}/${step}?${params}`;
}

/** 주소 뒤에 붙은 값에서 읽는다. 이 행사의 회차가 아니면 undefined */
export function bookingTargetOf(event: PublicEvent, values: Record<string, string | string[] | undefined>): BookingTarget | undefined {
  const sessionIds = (singleValue(values.sessions) ?? "").split("-").map(Number);
  const bundle = singleValue(values.bundle);
  const bundleProductId = bundle ? Number(bundle) : undefined;
  const known =
    sessionIds.every((id) => event.sessions.some((session) => session.sessionId === id)) &&
    (bundleProductId === undefined || event.bundles.some((each) => each.bundleProductId === bundleProductId));
  return known ? { publicAddress: event.publicAddress, sessionIds, bundleProductId } : undefined;
}

/** 지정석을 고르는지, 매수만 고르는지. 묶음권에는 좌석이 없다 */
export function firstStepOf(event: PublicEvent, bundleProductId?: number): "seats" | "quantity" {
  return bundleProductId === undefined && event.zones.some((zone) => zone.kind === "DESIGNATED") ? "seats" : "quantity";
}
