import type { components } from "@/shared/api/schema";
import { formatLongMonthDay, formatMonthDay, formatMonthDayWeekday, koreanToday } from "@/shared/lib/koreanTime";

export type TicketSession = Pick<components["schemas"]["TicketSessionResponse"], "date" | "startTime">;
/** 들어갔는지, 갈 수 있는지까지 아는 회차 */
export type EntrySession = TicketSession & Pick<components["schemas"]["TicketSessionResponse"], "forfeited" | "cancelled" | "entered">;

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

/**
 * 입구에서 이미 찍은 티켓인지 — 하루짜리는 입장했으면, 묶음권은 오늘 회차에 입장했으면. 묶음권은 날이 바뀌면 다시 찍어야 한다.
 */
export function isScanned(sessions: readonly EntrySession[], today: string = koreanToday()): boolean {
  return sessions.some(({ date, entered }) => entered && (sessions.length === 1 || date === today));
}

/** 여러 날 티켓에서 날마다 알릴 것 — 입장 완료, 포기, 취소됨. 알릴 것이 없는 날은 빠진다 */
export function sessionNotes(
  sessions: readonly EntrySession[],
  forfeitTextOf: (date: string) => string = () => "포기",
): { key: string; text: string; entered: boolean }[] {
  return sessions.flatMap(({ date, startTime, forfeited, cancelled, entered }) => {
    const note = entered ? "입장 완료" : cancelled ? "취소됨" : forfeited ? forfeitTextOf(date) : undefined;
    return note ? [{ key: `${date} ${startTime}`, text: `${formatMonthDay(date)} ${note}`, entered }] : [];
  });
}
