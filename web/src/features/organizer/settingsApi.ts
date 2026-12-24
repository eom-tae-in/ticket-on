import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type BusinessDetails = Schemas["OrganizerBusinessDetailsResponse"];
export type BusinessInformation = Schemas["OwnerBusinessInformation"];
export type MaskedAccount = BusinessDetails["settlementAccount"];
export type OrganizerClosing = Schemas["OrganizerClosingResponse"];

export function businessDetailsKey(organizerId: number) {
  return ["organizer", "business-details", organizerId];
}

export function closingKey(organizerId: number) {
  return ["organizer", "closing", organizerId];
}

const pathOf = (organizerId: number) => ({ params: { path: { organizerId } } });

export function getBusinessDetails(organizerId: number): Promise<BusinessDetails> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/business-details", pathOf(organizerId)));
}

export async function requestAccountChange(organizerId: number, body: Schemas["ChangeSettlementAccountRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/settlement-account-change-requests", { ...pathOf(organizerId), body }));
}

export async function requestBusinessChange(organizerId: number, body: Schemas["ChangeBusinessInformationRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/business-information-change-requests", { ...pathOf(organizerId), body }));
}

/** 바꾼 이름을 돌려준다 */
export async function renameOrganizer(organizerId: number, name: string): Promise<string> {
  return (await call(api.PUT("/api/organizer/organizers/{organizerId}/name", { ...pathOf(organizerId), body: { name } }))).name;
}

export function getClosing(organizerId: number): Promise<OrganizerClosing> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/closing", pathOf(organizerId)));
}

export async function closeOrganizer(organizerId: number): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/closing", pathOf(organizerId)));
}
