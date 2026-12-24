import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type EntryStatus = Schemas["EntryStatusResponse"];
export type SessionEntryStatus = Schemas["SessionEntryStatusResponse"];
export type BookingStatus = Schemas["BookingStatusResponse"];
export type SessionSales = Schemas["SessionSalesResponse"];
export type BookerAgeGroups = Schemas["BookerAgeGroupsResponse"];
export type EventSales = Schemas["EventSalesResponse"];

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

export function getBookingStatus(path: EventPath): Promise<BookingStatus> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/booking-status", { params: { path } }));
}

export function getEventSales(path: EventPath): Promise<EventSales> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sales", { params: { path } }));
}

export async function pauseSales(path: EventPath, reason: string | null): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sales/pause", { params: { path }, body: { reason } }));
}

export async function resumeSales(path: EventPath): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sales/resume", { params: { path } }));
}
