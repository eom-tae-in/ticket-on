import type { components } from "@/shared/api/schema";

type SessionTime = Pick<components["schemas"]["PublicSession"], "startTime" | "operatingHours">;

/** 회차의 시각 — 회차형은 시작 시각(19:30), 종일형은 운영 시간(12:00 – 22:00) */
export function formatSessionTime({ startTime, operatingHours }: SessionTime): string {
  return startTime ?? (operatingHours ? `${operatingHours.openTime} – ${operatingHours.closeTime}` : "");
}
