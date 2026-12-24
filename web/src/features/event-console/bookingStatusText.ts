import { formatSession } from "@/shared/lib/sessionTime";
import type { BadgeTone } from "@/shared/ui/Badge";
import type { BookingStatus, SessionSales } from "./eventConsoleApi";

export const SESSION_STATES: Record<SessionSales["state"], { name: string; tone: BadgeTone }> = {
  CANCELLED: { name: "취소됨", tone: "danger" },
  ENDED: { name: "종료", tone: "neutral" },
  SALES_CLOSED: { name: "예매 마감", tone: "neutral" },
  BEFORE_OPEN: { name: "오픈 전", tone: "info" },
  SOLD_OUT: { name: "매진", tone: "neutral" },
  PAUSED: { name: "판매 중단", tone: "warning" },
  ON_SALE: { name: "판매 중", tone: "success" },
};

/** 83%. 한 자리라도 남았으면 100%로 올리지 않고, 팔 자리가 없으면 – */
export function percentOf({ soldCount, sellableCount }: BookingStatus["seats"]): string {
  if (sellableCount === 0) {
    return "–";
  }
  const percent = Math.round((soldCount / sellableCount) * 100);
  return `${soldCount < sellableCount ? Math.min(percent, 99) : percent}%`;
}

/** 더 볼 것이 남은 회차 — 끝나지도 취소되지도 않았다 */
export function isUpcoming({ state }: SessionSales): boolean {
  return state !== "ENDED" && state !== "CANCELLED";
}

export const WHOLE_EVENT = "all";

/** 전체 회차와 회차마다 — 고르는 칸에 넣는다 */
export function scopeOptions(sessions: readonly SessionSales[]) {
  return [{ value: WHOLE_EVENT, label: "전체 회차" }, ...sessions.map((session) => ({ value: String(session.sessionId), label: formatSession(session) }))];
}
