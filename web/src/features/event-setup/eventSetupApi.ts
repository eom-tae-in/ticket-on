import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type EventListData = Schemas["OrganizerEventListResponse"];
export type DraftEvent = EventListData["drafts"][number];
export type ListedEvent = EventListData["inProgress"][number];
export type EventWizard = Schemas["EventWizardResponse"];
export type BasicInformation = Schemas["EventBasicInformationRequest"];
export type EventType = BasicInformation["type"];
export type EventCategories = Schemas["EventCategoriesResponse"];
export type BookingSettings = Schemas["EventBookingSettingsRequest"];
export type SavedBookingSettings = Schemas["EventBookingSettingsResponse"];
export type EventSchedule = Schemas["EventScheduleResponse"];
export type ScheduleDate = EventSchedule["dates"][number];
export type ScheduleSession = ScheduleDate["sessions"][number];
export type OperatingHours = Schemas["OperatingHoursRequest"];
export type FloorPlan = Schemas["FloorPlanResponse"];
export type Entrance = Schemas["EntranceResponse"];
export type SalesStartGap = Schemas["SalesStartGapResponse"];

/** 지금 만들고 있는 행사 */
export type EventPath = { organizerId: number; eventId: number };

export const EVENT_CATEGORIES_KEY = ["organizer", "event-categories"];

export function eventListKey(organizerId: number | string) {
  return ["organizer", "event-list", String(organizerId)];
}

/** 한 행사의 모든 조회. 무엇이든 저장하면 함께 새로 고친다 — 마지막 저장 시각과 진행 단계도 바뀐다 */
export function eventKey({ eventId }: { eventId: number }) {
  return ["organizer", "event", eventId];
}

export function eventPartKey(event: { eventId: number }, part: "wizard" | "schedule" | "floor-plan" | "pricing" | "entrances" | "sales-start" | "preview") {
  return [...eventKey(event), part];
}

export function getEventList(organizerId: number): Promise<EventListData> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events", { params: { path: { organizerId } } }));
}

export function duplicateEvent(path: EventPath): Promise<EventWizard> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/duplication", { params: { path } }));
}

export function getEventCategories(): Promise<EventCategories> {
  return call(api.GET("/api/organizer/event-categories"));
}

export function createEvent(organizerId: number, body: BasicInformation): Promise<EventWizard> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events", { params: { path: { organizerId } }, body }));
}

export function getEventWizard(path: EventPath): Promise<EventWizard> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}", { params: { path } }));
}

export function saveBasicInformation(path: EventPath, body: BasicInformation): Promise<EventWizard> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/basic-information", { params: { path }, body }));
}

export function uploadPoster(path: EventPath, poster: Blob): Promise<EventWizard> {
  const form = new FormData();
  form.append("poster", poster, "poster.jpg");
  return call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/poster", {
      params: { path },
      // 명세에는 파일이 글자로 적혀 있다. 실제로는 폼 데이터를 그대로 보낸다
      body: { poster: "" },
      bodySerializer: () => form,
    }),
  );
}

export function saveBookingSettings(path: EventPath, body: BookingSettings): Promise<EventWizard> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/booking-settings", { params: { path }, body }));
}

export function getSchedule(path: EventPath): Promise<EventSchedule> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule", { params: { path } }));
}

export function chooseSessionMode(path: EventPath, body: Schemas["ChooseSessionModeRequest"]): Promise<EventSchedule> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/session-mode", { params: { path }, body }));
}

export function addTimedSession(path: EventPath, body: Schemas["AddTimedSessionRequest"]): Promise<EventSchedule> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/sessions", { params: { path }, body }));
}

export function addAllDayDate(path: EventPath, date: string): Promise<EventSchedule> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/dates", { params: { path }, body: { date } }));
}

export function changeSessionDateTime(
  path: EventPath & { sessionId: number },
  body: Schemas["ChangeSessionDateTimeRequest"],
): Promise<EventSchedule> {
  return call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/sessions/{sessionId}/date-time", {
      params: { path },
      body,
    }),
  );
}

export function changePerformers(path: EventPath & { sessionId: number }, performers: string | null): Promise<EventSchedule> {
  return call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/sessions/{sessionId}/performers", {
      params: { path },
      body: { performers },
    }),
  );
}

export async function removeSession(path: EventPath & { sessionId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/sessions/{sessionId}", { params: { path } }));
}

export async function removeDate(path: EventPath & { date: string }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/dates/{date}", { params: { path } }));
}

export async function overrideOperatingHours(path: EventPath & { date: string }, body: OperatingHours): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/dates/{date}/operating-hours", { params: { path }, body }),
  );
}

export async function followDefaultOperatingHours(path: EventPath & { date: string }): Promise<void> {
  await call(
    api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/dates/{date}/operating-hours", { params: { path } }),
  );
}

export function getFloorPlan(path: EventPath): Promise<FloorPlan> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/floor-plan", { params: { path } }));
}

export async function getEntrances(path: EventPath): Promise<Entrance[]> {
  return (await call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances", { params: { path } }))).entrances;
}

export async function addEntrance(path: EventPath, name: string): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances", { params: { path }, body: { name } }));
}

export async function renameEntrance(path: EventPath & { entranceId: number }, name: string): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances/{entranceId}", { params: { path }, body: { name } }),
  );
}

export async function removeEntrance(path: EventPath & { entranceId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/entrances/{entranceId}", { params: { path } }));
}

export async function getSalesStartGaps(path: EventPath): Promise<SalesStartGap[]> {
  return (await call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sales-start", { params: { path } }))).gaps;
}

export function startSales(path: EventPath): Promise<Schemas["StartSalesResponse"]> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sales-start", { params: { path } }));
}

/** 관객 화면을 그대로 여는 주소. 예매는 되지 않는다. 부를 때마다 같은 주소다 */
export async function getPreviewPage(path: EventPath): Promise<string> {
  const { publicAddress, previewToken } = await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/preview-link", { params: { path } }),
  );
  return `/events/${publicAddress}?preview=${previewToken}`;
}
