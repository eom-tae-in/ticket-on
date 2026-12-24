import type { components } from "@/shared/api/schema";
import { formatLongMonthDay, formatMonthDayWeekday } from "@/shared/lib/koreanTime";

export type TicketSession = Pick<components["schemas"]["TicketSessionResponse"], "date" | "startTime">;

/** 회차 하나 — "3/15 (일) 19:30". 종일형은 날짜만 */
export function sessionText({ date, startTime }: TicketSession): string {
  return [formatMonthDayWeekday(date), startTime].filter(Boolean).join(" ");
}

/** 여러 회차를 짧게 — 하나면 "3/15 (일) 19:30", 여러 날이면 "8/28 (금) – 8/30 (일)" */
export function sessionsText(sessions: readonly TicketSession[]): string {
  const [first, last] = [sessions[0], sessions[sessions.length - 1]];
  if (!first || sessions.length === 1) {
    return first ? sessionText(first) : "";
  }
  return first.date === last.date
    ? `${formatMonthDayWeekday(first.date)} ${sessions.map(({ startTime }) => startTime).join(", ")}`
    : `${formatMonthDayWeekday(first.date)} – ${formatMonthDayWeekday(last.date)}`;
}

/** 티켓 화면에 크게 적는 일시 — "3월 15일 (일) 19:30". 여러 날이면 "8월 28일 (금) – 8월 30일 (일)" */
export function longSessionsText(sessions: readonly TicketSession[]): string {
  const [first, last] = [sessions[0], sessions[sessions.length - 1]];
  if (!first || sessions.length === 1) {
    return first ? [formatLongMonthDay(first.date), first.startTime].filter(Boolean).join(" ") : "";
  }
  return `${formatLongMonthDay(first.date)} – ${formatLongMonthDay(last.date)}`;
}
