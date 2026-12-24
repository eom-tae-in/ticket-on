import type { PublicEvent } from "@/shared/event/loadEvent";
import { formatMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";
import { formatSessionTime } from "@/shared/lib/sessionTime";
import type { BookingTarget } from "./bookingTarget";

/** 고른 회차 — "3/15 (일) 19:30 · 김배우 · 최배우". 묶음권이면 "8/28 · 8/29 · 8/30" */
export function sessionLabelOf(event: PublicEvent, { sessionIds, bundleProductId }: BookingTarget): string {
  const sessions = event.sessions.filter((session) => sessionIds.includes(session.sessionId));
  if (bundleProductId !== undefined) {
    return sessions.map((session) => (session.startTime ? `${formatMonthDay(session.date)} ${session.startTime}` : formatMonthDay(session.date))).join(" · ");
  }
  return sessions
    .map((session) => [`${formatMonthDayWeekday(session.date)} ${formatSessionTime(session)}`, session.performers].filter(Boolean).join(" · "))
    .join(", ");
}
