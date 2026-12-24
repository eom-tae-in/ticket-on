import { ApiError } from "@/shared/api/ApiError";
import { api, call } from "@/shared/api/client";
import type { components, operations } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type OrganizerList = Schemas["OrganizerListResponse"];
export type OrganizerListItem = Schemas["OrganizerListItem"];
export type OrganizerDossier = Schemas["OrganizerDossierResponse"];
export type OrganizerSuspension = Schemas["OrganizerSuspensionResponse"];
export type SuspensionStage = Schemas["SuspensionItem"]["stage"];
export type AdminEventList = Schemas["AdminEventListResponse"];
export type AdminEventListItem = Schemas["AdminEventListItem"];
export type OtherGenre = Schemas["OtherGenreItem"];
export type FoundBooking = Schemas["FoundBookingItem"];
export type AdminBooking = Schemas["AdminBookingResponse"];
export type FoundAudience = Schemas["FoundAudienceResponse"];
export type FoundStaff = Schemas["FoundStaffResponse"];
export type OrganizerFilter = NonNullable<NonNullable<operations["organizers"]["parameters"]["query"]>["filter"]>;
export type EventFilter = NonNullable<NonNullable<operations["events"]["parameters"]["query"]>["filter"]>;

export const ORGANIZERS_KEY = ["admin", "organizers"];
export const EVENTS_KEY = ["admin", "events"];

type Search<Filter> = { filter: Filter; keyword: string; page: number };

export function getOrganizers({ filter, keyword, page }: Search<OrganizerFilter>): Promise<OrganizerList> {
  return call(api.GET("/api/admin/organizers", { params: { query: { filter, keyword: keyword || undefined, page } } }));
}

export function getOrganizerDossier(organizerId: number): Promise<OrganizerDossier> {
  return call(api.GET("/api/admin/organizers/{organizerId}", { params: { path: { organizerId } } }));
}

export async function resetOrganizerLogo(organizerId: number): Promise<void> {
  await call(api.POST("/api/admin/organizers/{organizerId}/logo-reset", { params: { path: { organizerId } } }));
}

export function getOrganizerSuspension(organizerId: number): Promise<OrganizerSuspension> {
  return call(api.GET("/api/admin/organizers/{organizerId}/suspension", { params: { path: { organizerId } } }));
}

export async function suspendOrganizer(organizerId: number, suspension: Schemas["SuspendOrganizerRequest"]): Promise<void> {
  await call(api.POST("/api/admin/organizers/{organizerId}/suspension", { params: { path: { organizerId } }, body: suspension }));
}

export async function liftOrganizerSuspension(organizerId: number): Promise<void> {
  await call(api.POST("/api/admin/organizers/{organizerId}/suspension/lift", { params: { path: { organizerId } } }));
}

export function getEvents({ filter, keyword, page }: Search<EventFilter>): Promise<AdminEventList> {
  return call(api.GET("/api/admin/events", { params: { query: { filter, keyword: keyword || undefined, page } } }));
}

export async function takeDownEventPage(eventId: number, reason: string): Promise<void> {
  await call(api.POST("/api/admin/events/{eventId}/page/takedown", { params: { path: { eventId } }, body: { reason } }));
}

export async function restoreEventPage(eventId: number): Promise<void> {
  await call(api.POST("/api/admin/events/{eventId}/page/restoration", { params: { path: { eventId } } }));
}

export async function getOtherGenres(): Promise<OtherGenre[]> {
  return (await call(api.GET("/api/admin/other-genres"))).genres;
}

export async function promoteCategory({ type, name }: Pick<OtherGenre, "type" | "name">): Promise<void> {
  await call(api.POST("/api/admin/categories", { body: { type, name } }));
}

/** 예매번호나 이메일로 찾은 예매 */
export function findBookings(keyword: string): Promise<Schemas["FoundBookingsResponse"]> {
  return call(api.POST("/api/admin/bookings/search", { body: { keyword } }));
}

export function getAdminBooking(bookingId: number): Promise<AdminBooking> {
  return call(api.GET("/api/admin/bookings/{bookingId}", { params: { path: { bookingId } } }));
}

export async function registerCancellationInquiry(
  bookingId: number,
  inquiry: Schemas["RegisterCancellationInquiryRequest"],
): Promise<number> {
  const registered = await call(
    api.POST("/api/admin/bookings/{bookingId}/cancellation-inquiries", { params: { path: { bookingId } }, body: inquiry }),
  );
  return registered.inquiryId;
}

export async function registerInformationRequest(
  bookingId: number,
  request: Schemas["RegisterInformationRequestRequest"],
): Promise<number> {
  const registered = await call(
    api.POST("/api/admin/bookings/{bookingId}/organizer-information-requests", { params: { path: { bookingId } }, body: request }),
  );
  return registered.requestId;
}

/** 이메일이나 전화번호로 찾은 관객. 없으면 null */
export function findAudience(keyword: string): Promise<FoundAudience | null> {
  return orNull("AUDIENCE_NOT_FOUND", call(api.POST("/api/admin/audiences/search", { body: { keyword } })));
}

export async function suspendAudience(audienceAccountId: number, reason: string): Promise<void> {
  await call(
    api.POST("/api/admin/audiences/{audienceAccountId}/suspension", { params: { path: { audienceAccountId } }, body: { reason } }),
  );
}

export async function liftAudienceSuspension(audienceAccountId: number): Promise<void> {
  await call(api.POST("/api/admin/audiences/{audienceAccountId}/suspension/lift", { params: { path: { audienceAccountId } } }));
}

/** 닉네임이나 이메일로 찾은 운영진. 없으면 null */
export function findStaff(keyword: string): Promise<FoundStaff | null> {
  return orNull("STAFF_NOT_FOUND", call(api.POST("/api/admin/staff/search", { body: { keyword } })));
}

export async function resetNickname(staffAccountId: number): Promise<void> {
  await call(api.POST("/api/admin/staff/{staffAccountId}/nickname-reset", { params: { path: { staffAccountId } } }));
}

export async function resetIntroduction(staffAccountId: number): Promise<void> {
  await call(api.POST("/api/admin/staff/{staffAccountId}/introduction-reset", { params: { path: { staffAccountId } } }));
}

async function orNull<Found>(notFoundCode: string, found: Promise<Found>): Promise<Found | null> {
  try {
    return await found;
  } catch (error) {
    if (error instanceof ApiError && error.code === notFoundCode) {
      return null;
    }
    throw error;
  }
}
