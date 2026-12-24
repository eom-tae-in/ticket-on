import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

/** 주최자가 보는 행사 — 행사 만들기와 판매를 시작한 뒤의 화면이 함께 쓴다 */
type Schemas = components["schemas"];

export type EventWizard = Schemas["EventWizardResponse"];
export type EventSchedule = Schemas["EventScheduleResponse"];
export type ScheduleDate = EventSchedule["dates"][number];
export type ScheduleSession = ScheduleDate["sessions"][number];
export type FloorPlan = Schemas["FloorPlanResponse"];
export type Zone = FloorPlan["zones"][number];
export type SeatBlock = FloorPlan["blocks"][number];
export type Seat = SeatBlock["seats"][number];
export type StaffSeats = Schemas["StaffSeatsResponse"];
export type SessionStaffSeats = StaffSeats["sessions"][number];

/** 주최자의 행사 하나 */
export type EventPath = { organizerId: number; eventId: number };

/** 한 행사의 모든 조회. 무엇이든 저장하면 함께 새로 고친다 — 마지막 저장 시각과 진행 단계도 바뀐다 */
export function eventKey({ eventId }: { eventId: number }) {
  return ["organizer", "event", eventId];
}

type EventPart =
  | "wizard"
  | "booking-status"
  | "sales"
  | "schedule"
  | "floor-plan"
  | "staff-seats"
  | "pricing"
  | "entrances"
  | "checkin-account"
  | "entry-status"
  | "settlement"
  | "today-entrances"
  | "sales-start"
  | "preview"
  | "invitations"
  | "changes"
  | "corrections"
  | "invitable-places"
  | "recommended-seats";

export function eventPartKey(event: { eventId: number }, part: EventPart) {
  return [...eventKey(event), part];
}

export function getEventWizard(path: EventPath): Promise<EventWizard> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}", { params: { path } }));
}

export function getSchedule(path: EventPath): Promise<EventSchedule> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule", { params: { path } }));
}

export function getFloorPlan(path: EventPath): Promise<FloorPlan> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/floor-plan", { params: { path } }));
}

/** 회차마다의 관계자석 — 판매 제외 좌석과 수량형 구역의 관계자 확보 수 */
export function getStaffSeats(path: EventPath): Promise<StaffSeats> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats", { params: { path } }));
}
