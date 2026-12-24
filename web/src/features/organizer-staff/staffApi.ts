import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type StaffList = Schemas["StaffListResponse"];
export type StaffMember = StaffList["members"][number];
export type StaffInvitation = StaffList["invitations"][number];

export function staffKey(organizerId: number) {
  return ["organizer", "staff", organizerId];
}

export function getStaff(organizerId: number): Promise<StaffList> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/staff", { params: { path: { organizerId } } }));
}

export async function inviteOperator(organizerId: number, email: string): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/staff-invitations", { params: { path: { organizerId } }, body: { email } }));
}

export async function cancelInvitation(organizerId: number, invitationId: number): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/staff-invitations/{invitationId}/cancellation", {
      params: { path: { organizerId, invitationId } },
    }),
  );
}

export async function removeOperator(organizerId: number, staffAccountId: number): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/staff/{staffAccountId}/removal", { params: { path: { organizerId, staffAccountId } } }),
  );
}

export async function transferOwnership(organizerId: number, staffAccountId: number): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/staff/{staffAccountId}/ownership-transfer", {
      params: { path: { organizerId, staffAccountId } },
    }),
  );
}

export async function submitOwnershipClaim(organizerId: number, reason: string): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/ownership-claims", { params: { path: { organizerId } }, body: { reason } }));
}

export async function leaveOrganizer(organizerId: number): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/departure", { params: { path: { organizerId } } }));
}
