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
export type Zone = FloorPlan["zones"][number];
export type SeatBlock = FloorPlan["blocks"][number];
export type Seat = SeatBlock["seats"][number];
export type SeatAttribute = Seat["attribute"];
export type SeatingTemplate = Schemas["SeatingTemplateResponse"];
export type NewZone = Schemas["AddZoneRequest"];
export type Pricing = Schemas["PricingStepResponse"];
export type SessionPrices = Pricing["sessions"][number];
export type PriceAdjustment = Schemas["SessionPriceAdjustmentRequest"];
export type Discount = Schemas["DiscountRequest"];
export type DiscountPeriod = Schemas["DiscountPeriodRequest"];
export type EarlyBird = Pricing["earlyBirds"][number];
export type NewEarlyBird = Schemas["EarlyBirdRequest"];
export type Coupon = Pricing["coupons"][number];
export type NewCoupon = Schemas["IssueCouponRequest"];
export type BundleProduct = Pricing["bundleProducts"][number];
export type NewBundleProduct = Schemas["BundleProductRequest"];
export type Entrance = Schemas["EntranceResponse"];
export type StaffSeats = Schemas["StaffSeatsResponse"];
export type SessionStaffSeats = StaffSeats["sessions"][number];
export type SalesStartGap = Schemas["SalesStartGapResponse"];

/** 배치도 위의 자리 */
export type Point = Schemas["CanvasPointResponse"];

/** 지금 만들고 있는 행사 */
export type EventPath = { organizerId: number; eventId: number };

export const SEATING_TEMPLATES_KEY = ["organizer", "seating-templates"];
export const EVENT_CATEGORIES_KEY = ["organizer", "event-categories"];

export function eventListKey(organizerId: number | string) {
  return ["organizer", "event-list", String(organizerId)];
}

/** 한 행사의 모든 조회. 무엇이든 저장하면 함께 새로 고친다 — 마지막 저장 시각과 진행 단계도 바뀐다 */
export function eventKey({ eventId }: { eventId: number }) {
  return ["organizer", "event", eventId];
}

export function eventPartKey(event: { eventId: number }, part: "wizard" | "schedule" | "floor-plan" | "staff-seats" | "pricing" | "entrances" | "sales-start" | "preview") {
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

/** 회차마다의 관계자석 — 판매 제외 좌석과 수량형 구역의 관계자 확보 수 */
export function getStaffSeats(path: EventPath): Promise<StaffSeats> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats", { params: { path } }));
}

/** sessionIds가 없으면 전 회차 */
export function changeSeatExclusion(path: EventPath, body: Schemas["ChangeSeatExclusionRequest"]): Promise<StaffSeats> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats/exclusion", { params: { path }, body }));
}

/** sessionIds가 없으면 전 회차 */
export function changeStaffReservation(path: EventPath, body: Schemas["ChangeStaffReservationRequest"]): Promise<StaffSeats> {
  return call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/staff-seats/reservation", { params: { path }, body }));
}

export function getSeatingTemplates(): Promise<SeatingTemplate[]> {
  return call(api.GET("/api/organizer/seating-templates"));
}

export async function applySeatingTemplate(path: EventPath, body: Schemas["ApplySeatingTemplateRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/floor-plan/template", { params: { path }, body }));
}

export async function addSeatBlock(path: EventPath, body: Schemas["AddSeatBlockRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/blocks", { params: { path }, body }));
}

export async function renameSeatBlock(path: EventPath & { blockId: number }, name: string): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/blocks/{blockId}/name", { params: { path }, body: { name } }),
  );
}

export async function moveSeatBlock(path: EventPath & { blockId: number }, position: Point): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/blocks/{blockId}/position", { params: { path }, body: position }),
  );
}

export async function rotateSeatBlock(path: EventPath & { blockId: number }, degrees: number): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/blocks/{blockId}/angle", { params: { path }, body: { degrees } }),
  );
}

export async function removeSeatBlock(path: EventPath & { blockId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/blocks/{blockId}", { params: { path } }));
}

export async function placeStage(path: EventPath, position: Point): Promise<void> {
  await call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/stage", { params: { path }, body: position }));
}

/** zoneId가 null이면 배정을 푼다 */
export async function assignSeats(path: EventPath, seatIds: number[], zoneId: number | null): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/seats/zone", { params: { path }, body: { seatIds, zoneId } }),
  );
}

export async function changeSeatAttribute(path: EventPath, seatIds: number[], attribute: SeatAttribute): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/seats/attribute", {
      params: { path },
      body: { seatIds, attribute },
    }),
  );
}

export async function activateSeats(path: EventPath, seatIds: number[], active: boolean): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/seats/activation", {
      params: { path },
      body: { seatIds, active },
    }),
  );
}

export async function addZone(path: EventPath, body: NewZone): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/zones", { params: { path }, body }));
}

export async function changeZone(path: EventPath & { zoneId: number }, body: Schemas["ChangeZoneRequest"]): Promise<void> {
  await call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/zones/{zoneId}", { params: { path }, body }));
}

export async function removeZone(path: EventPath & { zoneId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/zones/{zoneId}", { params: { path } }));
}

export function getPricing(path: EventPath): Promise<Pricing> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/pricing", { params: { path } }));
}

export async function changePriceAdjustment(path: EventPath & { sessionId: number }, body: PriceAdjustment): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/schedule/sessions/{sessionId}/price-adjustment", {
      params: { path },
      body,
    }),
  );
}

export async function addEarlyBird(path: EventPath, body: NewEarlyBird): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/early-birds", { params: { path }, body }));
}

export async function changeEarlyBird(path: EventPath & { earlyBirdId: number }, body: NewEarlyBird): Promise<void> {
  await call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/early-birds/{earlyBirdId}", { params: { path }, body }));
}

export async function removeEarlyBird(path: EventPath & { earlyBirdId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/early-birds/{earlyBirdId}", { params: { path } }));
}

export async function issueCoupon(path: EventPath, body: NewCoupon): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/coupons", { params: { path }, body }));
}

export async function changeCoupon(path: EventPath & { couponId: number }, body: Schemas["ChangeCouponRequest"]): Promise<void> {
  await call(api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/coupons/{couponId}", { params: { path }, body }));
}

export async function removeCoupon(path: EventPath & { couponId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/coupons/{couponId}", { params: { path } }));
}

export async function addBundleProduct(path: EventPath, body: NewBundleProduct): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/bundle-products", { params: { path }, body }));
}

export async function changeBundleProduct(path: EventPath & { bundleProductId: number }, body: NewBundleProduct): Promise<void> {
  await call(
    api.PUT("/api/organizer/organizers/{organizerId}/events/{eventId}/bundle-products/{bundleProductId}", { params: { path }, body }),
  );
}

export async function removeBundleProduct(path: EventPath & { bundleProductId: number }): Promise<void> {
  await call(api.DELETE("/api/organizer/organizers/{organizerId}/events/{eventId}/bundle-products/{bundleProductId}", { params: { path } }));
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
