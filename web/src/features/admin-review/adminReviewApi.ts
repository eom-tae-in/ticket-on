import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type WorkItem = Schemas["AdminWorkItem"];
export type WorkKind = WorkItem["kind"];
export type ApplicationReview = Schemas["OrganizerApplicationReviewResponse"];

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

export async function logOutAdmin(): Promise<void> {
  await call(api.POST("/api/auth/admin/logout"));
}
