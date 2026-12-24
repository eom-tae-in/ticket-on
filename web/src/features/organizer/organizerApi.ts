import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { OrganizerHome } from "@/shared/organizer/organizerHomeApi";

export * from "@/shared/organizer/organizerHomeApi";

type Schemas = components["schemas"];

export type Affiliation = OrganizerHome["affiliations"][number];
export type ReceivedInvitation = OrganizerHome["receivedInvitations"][number];
export type OrganizerApplication = Schemas["SubmitOrganizerApplicationRequest"];

export const MY_PROFILE_KEY = ["organizer", "my-profile"];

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
