import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type InvitationList = Schemas["InvitationListResponse"];
export type Invitation = InvitationList["invitations"][number];
export type InvitationTicket = Invitation["tickets"][number];
export type InvitationSession = Invitation["sessions"][number];
export type DirectNotice = InvitationList["directNotices"][number];
export type Delivery = Invitation["delivery"];
export type InvitationKind = Invitation["kind"];
export type InvitablePlaces = Schemas["InvitablePlacesResponse"];
export type RecommendedSeats = Schemas["RecommendedSeatsResponse"];
export type NewInvitations = Schemas["IssueInvitationsRequest"];
export type Guest = NewInvitations["guests"][number];
export type IssuedInvitation = Schemas["IssuedInvitationResponse"];

/** 받는 사람으로 찾는다. 비우면 전부 */
export function getInvitations(path: EventPath, keyword: string): Promise<InvitationList> {
  return call(
    api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations", {
      params: { path, query: { keyword: keyword || undefined } },
    }),
  );
}

/** 지금 초대에 쓸 수 있는 자리 */
export function getInvitablePlaces(path: EventPath, sessionIds: number[]): Promise<InvitablePlaces> {
  return call(
    api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations/places", { params: { path, query: { sessionIds } } }),
  );
}

/** 붙어 앉을 자리 추천. zoneId가 없으면 모든 구역에서 찾는다 */
export function getRecommendedSeats(path: EventPath, query: { sessionId: number; zoneId?: number; count: number }): Promise<RecommendedSeats> {
  return call(
    api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations/recommended-seats", { params: { path, query } }),
  );
}

export async function issueInvitations(path: EventPath, body: NewInvitations): Promise<IssuedInvitation[]> {
  const issued = await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations", { params: { path }, body }));
  return issued.invitations;
}

export async function recallInvitation(path: EventPath & { invitationId: number }, ticketIds: number[]): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations/{invitationId}/recall", {
      params: { path },
      body: { ticketIds },
    }),
  );
}

export async function resendInvitation(path: EventPath & { invitationId: number }, body: Schemas["ResendInvitationRequest"]): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations/{invitationId}/resend", { params: { path }, body }),
  );
}

export async function confirmDirectNotice(path: EventPath & { noticeId: number }): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/invitations/direct-notices/{noticeId}/confirm", { params: { path } }),
  );
}
