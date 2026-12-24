import type { components } from "@/shared/api/schema";
import { formatSession } from "@/shared/lib/sessionTime";

/** 3/21 (토) 14:00 – 16:00. 종료 시각이 없으면 시작까지, 종일형이면 날짜만 */
export function formatSessionPeriod(session: components["schemas"]["SessionDateTimeResponse"]): string {
  return [formatSession(session), session.endTime?.slice(0, 5)].filter(Boolean).join(" – ");
}
