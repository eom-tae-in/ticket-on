import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type OrganizerHome = Schemas["OrganizerHomeResponse"];
export type Affiliation = OrganizerHome["affiliations"][number];
export type ReceivedInvitation = OrganizerHome["receivedInvitations"][number];
export type OrganizerApplication = Schemas["SubmitOrganizerApplicationRequest"];

export const ORGANIZER_HOME_KEY = ["organizer", "home"];
export const MY_PROFILE_KEY = ["organizer", "my-profile"];

export function getOrganizerHome(): Promise<OrganizerHome> {
  return call(api.GET("/api/organizer/home"));
}

export async function getMyNickname(): Promise<string> {
  return (await call(api.GET("/api/organizer/account/profile"))).nickname;
}

export async function submitApplication(body: OrganizerApplication): Promise<void> {
  await call(api.POST("/api/organizer/applications", { body }));
}

export async function acceptInvitation(invitationId: number): Promise<void> {
  await call(api.POST("/api/organizer/staff-invitations/{invitationId}/acceptance", { params: { path: { invitationId } } }));
}

export async function declineInvitation(invitationId: number): Promise<void> {
  await call(api.POST("/api/organizer/staff-invitations/{invitationId}/declination", { params: { path: { invitationId } } }));
}

export async function logOut(): Promise<void> {
  await call(api.POST("/api/auth/staff/logout"));
}
