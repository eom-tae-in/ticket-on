import type { PublicEvent } from "@/shared/event/loadEvent";
import { formatNumber } from "@/shared/lib/money";

export type Session = PublicEvent["sessions"][number];

/** 회차가 있는 날. 고를 수 없으면 까닭이 붙는다 */
export type SessionDay = { date: string; unavailable?: string };

/** 회차를 고를 수 있는지와 그 까닭 */
export function sessionStateOf({ status, badge, remaining }: Session, unit = "석"): { label: string; selectable: boolean } {
  if (status === "CANCELLED") {
    return { label: "취소된 회차", selectable: false };
  }
  if (status !== "ON_SALE") {
    return { label: "예매 마감", selectable: false };
  }
  return badge === "SOLD_OUT" ? { label: "매진", selectable: false } : { label: `잔여 ${formatNumber(remaining ?? 0)}${unit}`, selectable: true };
}

/** 그날 고를 수 있는 회차가 하나뿐이면 그것 */
export function onlyChoice(sessions: Session[], date: string): number | undefined {
  const selectable = sessions.filter((session) => session.date === date && sessionStateOf(session).selectable);
  return selectable.length === 1 ? selectable[0].sessionId : undefined;
}

/** 회차가 있는 날. 이미 끝난 날은 뺀다 */
export function daysOf(sessions: Session[]): SessionDay[] {
  const upcoming = sessions.filter((session) => session.status !== "ENDED");
  return [...new Set(upcoming.map((session) => session.date))].map((date) => {
    const onDate = upcoming.filter((session) => session.date === date);
    if (onDate.some((session) => sessionStateOf(session).selectable)) {
      return { date };
    }
    return { date, unavailable: onDate.some((session) => session.badge === "SOLD_OUT") ? "매진" : "마감" };
  });
}

export function monthOf(date: string): string {
  return `${Number(date.slice(0, 4))}년 ${Number(date.slice(5, 7))}월`;
}
