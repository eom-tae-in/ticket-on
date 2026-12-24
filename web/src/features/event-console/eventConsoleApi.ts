import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type EntryStatus = Schemas["EntryStatusResponse"];
export type SessionEntryStatus = Schemas["SessionEntryStatusResponse"];

/** 회차를 고르지 않으면 서버가 지금 볼 회차를 고른다 */
export async function getEntryStatus(path: EventPath, sessionId?: number): Promise<EntryStatus> {
  return call(
    api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/entry-status", { params: { path, query: { sessionId } } }),
  );
}

/** 입구 id마다 오늘 들어온 티켓 수. 아무도 들어오지 않은 입구는 없다 */
export async function getTodayEntrances(path: EventPath): Promise<Map<number, number>> {
  const { entrances } = await call(
    api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/entry-status/today-entrances", { params: { path } }),
  );
  return new Map(entrances.map(({ entranceId, enteredCount }) => [entranceId, enteredCount]));
}
