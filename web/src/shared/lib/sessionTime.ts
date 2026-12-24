import type { components } from "@/shared/api/schema";
import { formatMonthDayWeekday } from "./koreanTime";

type SessionTime = Pick<components["schemas"]["PublicSession"], "startTime" | "operatingHours">;

/** 회차의 시각 — 회차형은 시작 시각(19:30), 종일형은 운영 시간(12:00 – 22:00) */
export function formatSessionTime({ startTime, operatingHours }: SessionTime): string {
  return startTime ?? (operatingHours ? `${operatingHours.openTime} – ${operatingHours.closeTime}` : "");
}

/** 9/17 (목) 19:30. 종일형이면 날짜만 */
export function formatSession({ date, startTime }: { date: string; startTime?: string | null }): string {
  return [formatMonthDayWeekday(date), startTime?.slice(0, 5)].filter(Boolean).join(" ");
}
