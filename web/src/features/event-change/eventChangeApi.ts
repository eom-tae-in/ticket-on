import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";
import type { EventPath } from "@/shared/event/organizerEventApi";

type Schemas = components["schemas"];

export type SessionPath = EventPath & { sessionId: number };
export type SessionCancellation = Schemas["SessionCancellationImpactResponse"];
export type EventCancellation = Schemas["EventCancellationImpactResponse"];
export type CancellationImpact = Schemas["CancellationImpactResponse"];
export type RefundLine = Schemas["RefundLineResponse"];
export type Interruption = Schemas["InterruptionImpactResponse"];
export type Delay = Schemas["DelayImpactResponse"];
export type PerformerChange = Schemas["PerformerChangePreviewResponse"];
export type PostponementForm = Schemas["PostponementFormResponse"];
export type VenueChangeForm = Schemas["VenueChangeFormResponse"];
export type MovingSession = VenueChangeForm["sessions"][number];
export type NewFloorPlan = Schemas["NewFloorPlanResponse"];
export type ZoneSeats = NewFloorPlan["zones"][number];
export type Cause = Schemas["CancelRequest"]["cause"];
type CancelRequest = Schemas["CancelRequest"];
type CancellationResult = Schemas["CancellationResponse"];

export function getSessionCancellation(path: SessionPath): Promise<SessionCancellation> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/cancellation", { params: { path } }));
}

export function cancelSession(path: SessionPath, body: CancelRequest): Promise<CancellationResult> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/cancellation", { params: { path }, body }));
}

export function getEventCancellation(path: EventPath): Promise<EventCancellation> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/cancellation", { params: { path } }));
}

export function cancelEvent(path: EventPath, body: CancelRequest): Promise<CancellationResult> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/cancellation", { params: { path }, body }));
}

export function getInterruption(path: SessionPath): Promise<Interruption> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/interruption", { params: { path } }));
}

export function interruptPerformance(path: SessionPath, body: Schemas["InterruptPerformanceRequest"]): Promise<CancellationResult> {
  return call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/interruption", { params: { path }, body }));
}

export function getDelay(path: SessionPath): Promise<Delay> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/delay", { params: { path } }));
}

export function refundDelay(path: SessionPath, actualStart: string): Promise<Schemas["DelayRefundResponse"]> {
  return call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/delay", { params: { path }, body: { actualStart } }),
  );
}

export function getPerformerChange(path: SessionPath): Promise<PerformerChange> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/performer-change", { params: { path } }));
}

export async function announcePerformerChange(path: SessionPath, body: Schemas["AnnouncePerformerChangeRequest"]): Promise<void> {
  await call(
    api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/performer-change", { params: { path }, body }),
  );
}

export function getPostponementForm(path: SessionPath): Promise<PostponementForm> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/postponement", { params: { path } }));
}

export async function requestPostponement(path: SessionPath, body: Schemas["RequestPostponementRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/sessions/{sessionId}/postponement", { params: { path }, body }));
}

export function getVenueChangeForm(path: EventPath): Promise<VenueChangeForm> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/venue-change", { params: { path } }));
}

export async function requestVenueChange(path: EventPath, body: Schemas["RequestVenueChangeRequest"]): Promise<void> {
  await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/venue-change", { params: { path }, body }));
}

export function getNewFloorPlan(path: EventPath): Promise<NewFloorPlan> {
  return call(api.GET("/api/organizer/organizers/{organizerId}/events/{eventId}/venue-change/floor-plan", { params: { path } }));
}

/** 새 배치도의 초안. 그리던 것이 있으면 그것이다 */
export async function startNewFloorPlan(path: EventPath): Promise<number> {
  return (await call(api.POST("/api/organizer/organizers/{organizerId}/events/{eventId}/venue-change/floor-plan", { params: { path } }))).draftEventId;
}
