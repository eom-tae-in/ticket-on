import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type EntryStatus = Schemas["EntryStatusResponse"];
export type SessionEntryStatus = Schemas["SessionEntryStatusResponse"];
export type BookingStatus = Schemas["BookingStatusResponse"];
export type SessionSales = Schemas["SessionSalesResponse"];
export type BookerAgeGroups = Schemas["BookerAgeGroupsResponse"];
export type PendingChange = Schemas["PendingEventChangeResponse"];
export type EventSales = Schemas["EventSalesResponse"];

/** 회차를 고르지 않으면 서버가 지금 볼 회차를 고른다 */
export async function getEntryStatus(path: EventPath, sessionId?: number): Promise<EntryStatus> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/entry-status", { params: { path, query: { sessionId } } }));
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

/** 관리자의 승인을 기다리는 연기 · 장소 변경 */
export async function getPendingChanges(path: EventPath): Promise<PendingChange[]> {
  return (await call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/change-requests", { params: { path } }))).requests;
}

export async function withdrawChange(path: EventPath, requestId: number): Promise<void> {
  await call(
    api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/change-requests/{requestId}", {
      params: { path: { ...path, requestId } },
    }),
  );
}

export type EventCorrection = components["schemas"]["OpenEventCorrection"];

/** 관리자가 고쳐 달라고 한 것 가운데 아직 끝나지 않은 것 */
export async function getCorrections(path: EventPath): Promise<EventCorrection[]> {
  return (await call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/corrections", { params: { path } }))).corrections;
}

export async function reportCorrectionFixed(path: EventPath, correctionId: number): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/corrections/{correctionId}/fix", {
      params: { path: { ...path, correctionId } },
    }),
  );
}
