import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type WorkItem = Schemas["AdminWorkItem"];
export type WorkKind = WorkItem["kind"];
export type ApplicationReview = Schemas["OrganizerApplicationReviewResponse"];
export type QrReissueReview = Schemas["QrReissueRequestResponse"];
export type EventChangeReview = Schemas["EventChangeReviewResponse"];
export type ForceMajeureReview = Schemas["ForceMajeureReviewResponse"];

export const WORK_QUEUE_KEY = ["admin", "work-queue"];

export function applicationReviewKey(applicationId: number) {
  return ["admin", "organizer-application", applicationId];
}

export async function getWorkQueue(): Promise<WorkItem[]> {
  return (await call(api.GET("/api/admin/work-queue"))).items;
}

export function getApplicationReview(applicationId: number): Promise<ApplicationReview> {
  return call(api.GET("/api/admin/organizer-applications/{applicationId}", { params: { path: { applicationId } } }));
}

export async function approveApplication(applicationId: number): Promise<void> {
  await call(api.POST("/api/admin/organizer-applications/{applicationId}/approval", { params: { path: { applicationId } } }));
}

export async function rejectApplication(applicationId: number, reason: string): Promise<void> {
  await call(
    api.POST("/api/admin/organizer-applications/{applicationId}/rejection", {
      params: { path: { applicationId } },
      body: { reason },
    }),
  );
}

export function qrReissueKey(requestId: number) {
  return ["admin", "qr-reissue", requestId];
}

export function getQrReissueReview(requestId: number): Promise<QrReissueReview> {
  return call(api.GET("/api/admin/qr-reissue-requests/{requestId}", { params: { path: { requestId } } }));
}

export async function reissueQr(requestId: number, ticketIds: number[]): Promise<void> {
  await call(api.POST("/api/admin/qr-reissue-requests/{requestId}/approval", { params: { path: { requestId } }, body: { ticketIds } }));
}

export async function rejectQrReissue(requestId: number, reason: string): Promise<void> {
  await call(api.POST("/api/admin/qr-reissue-requests/{requestId}/rejection", { params: { path: { requestId } }, body: { reason } }));
}

export function forceMajeureKey(cancellationId: number) {
  return ["admin", "force-majeure", cancellationId];
}

export function getForceMajeureReview(cancellationId: number): Promise<ForceMajeureReview> {
  return call(api.GET("/api/admin/force-majeure-reviews/{cancellationId}", { params: { path: { cancellationId } } }));
}

/** 불가항력으로 인정해 배상을 면제한다 */
export async function exemptCompensation(cancellationId: number): Promise<void> {
  await call(api.POST("/api/admin/force-majeure-reviews/{cancellationId}/exemption", { params: { path: { cancellationId } } }));
}

export async function payCompensation(cancellationId: number): Promise<void> {
  await call(api.POST("/api/admin/force-majeure-reviews/{cancellationId}/payment", { params: { path: { cancellationId } } }));
}

export function eventChangeKey(requestId: number) {
  return ["admin", "event-change", requestId];
}

export function getEventChangeReview(requestId: number): Promise<EventChangeReview> {
  return call(api.GET("/api/admin/event-change-requests/{requestId}", { params: { path: { requestId } } }));
}

export async function approveEventChange(requestId: number): Promise<void> {
  await call(api.POST("/api/admin/event-change-requests/{requestId}/approval", { params: { path: { requestId } } }));
}

export async function rejectEventChange(requestId: number, reason: string): Promise<void> {
  await call(api.POST("/api/admin/event-change-requests/{requestId}/rejection", { params: { path: { requestId } }, body: { reason } }));
}

export async function logOutAdmin(): Promise<void> {
  await call(api.POST("/api/auth/admin/logout"));
}
