import { ApiError } from "@/shared/api/ApiError";
import { api, call } from "@/shared/api/client";
import type { components } from "@/shared/api/schema";

type Schemas = components["schemas"];

export type WorkItem = Schemas["AdminWorkItem"];
export type WorkKind = WorkItem["kind"];
export type ApplicationReview = Schemas["OrganizerApplicationReviewResponse"];
export type QrReissueReview = Schemas["QrReissueRequestResponse"];
export type EventChangeReview = Schemas["EventChangeReviewResponse"];
export type ForceMajeureReview = Schemas["ForceMajeureReviewResponse"];
export type OrganizerChangeReview = Schemas["OrganizerChangeRequestReviewResponse"];
export type OwnershipClaimReview = Schemas["OwnershipClaimReviewResponse"];
export type ChangeToConfirm = Schemas["ChangeToConfirmResponse"];
export type ReceivableReview = Schemas["ReceivableReviewResponse"];
export type OrganizerInformationReview = Schemas["OrganizerInformationReviewResponse"];
export type EventReports = Schemas["EventReportsReviewResponse"];
export type EventCorrection = Schemas["EventCorrectionReviewResponse"];
export type CancellationInquiry = Schemas["CancellationInquiryResponse"];
export type DelayImpact = Schemas["DelayImpactResponse"];
export type PerformerChange = Schemas["PerformerChangePreviewResponse"];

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
    api.POST("/api/admin/organizer-applications/{applicationId}/rejection", { params: { path: { applicationId } }, body: { reason } }),
  );
}

/** 새 신청을 닫힌 주최자의 다시 열기 신청으로 돌린다 */
export async function turnIntoReopening(applicationId: number, closedOrganizerId: number): Promise<void> {
  await call(
    api.POST("/api/admin/organizer-applications/{applicationId}/reopening", {
      params: { path: { applicationId } },
      body: { closedOrganizerId },
    }),
  );
}

export function organizerChangeKey(changeRequestId: number) {
  return ["admin", "organizer-change", changeRequestId];
}

export function getOrganizerChangeReview(changeRequestId: number): Promise<OrganizerChangeReview> {
  return call(api.GET("/api/admin/organizer-change-requests/{changeRequestId}", { params: { path: { changeRequestId } } }));
}

export async function approveOrganizerChange(changeRequestId: number): Promise<void> {
  await call(api.POST("/api/admin/organizer-change-requests/{changeRequestId}/approval", { params: { path: { changeRequestId } } }));
}

export async function rejectOrganizerChange(changeRequestId: number, reason: string): Promise<void> {
  await call(
    api.POST("/api/admin/organizer-change-requests/{changeRequestId}/rejection", {
      params: { path: { changeRequestId } },
      body: { reason },
    }),
  );
}

export function ownershipClaimKey(ownershipClaimId: number) {
  return ["admin", "ownership-claim", ownershipClaimId];
}

export function getOwnershipClaimReview(ownershipClaimId: number): Promise<OwnershipClaimReview> {
  return call(api.GET("/api/admin/ownership-claims/{ownershipClaimId}", { params: { path: { ownershipClaimId } } }));
}

export async function approveOwnershipClaim(ownershipClaimId: number): Promise<void> {
  await call(api.POST("/api/admin/ownership-claims/{ownershipClaimId}/approval", { params: { path: { ownershipClaimId } } }));
}

export async function rejectOwnershipClaim(ownershipClaimId: number, reason: string): Promise<void> {
  await call(
    api.POST("/api/admin/ownership-claims/{ownershipClaimId}/rejection", { params: { path: { ownershipClaimId } }, body: { reason } }),
  );
}

/** 뒤에 확인하는 변경 */
export type ChangeKind = "organizer-name-change" | "ownership-change";

export function changeKey(kind: ChangeKind, changeId: number) {
  return ["admin", kind, changeId];
}

export function getChangeToConfirm(kind: ChangeKind, changeId: number): Promise<ChangeToConfirm> {
  return call(
    kind === "organizer-name-change"
      ? api.GET("/api/admin/organizer-name-changes/{organizerNameChangeId}", { params: { path: { organizerNameChangeId: changeId } } })
      : api.GET("/api/admin/ownership-changes/{ownershipChangeId}", { params: { path: { ownershipChangeId: changeId } } }),
  );
}

export async function confirmChange(kind: ChangeKind, changeId: number): Promise<void> {
  await call(
    kind === "organizer-name-change"
      ? api.POST("/api/admin/organizer-name-changes/{organizerNameChangeId}/confirmation", {
          params: { path: { organizerNameChangeId: changeId } },
        })
      : api.POST("/api/admin/ownership-changes/{ownershipChangeId}/confirmation", { params: { path: { ownershipChangeId: changeId } } }),
  );
}

export function receivableKey(receivableId: number) {
  return ["admin", "receivable", receivableId];
}

export function getReceivableReview(receivableId: number): Promise<ReceivableReview> {
  return call(api.GET("/api/admin/receivables/{receivableId}", { params: { path: { receivableId } } }));
}

export async function confirmReceivablePayment(receivableId: number, paidOn: string): Promise<void> {
  await call(
    api.POST("/api/admin/receivables/{receivableId}/payment-confirmation", { params: { path: { receivableId } }, body: { paidOn } }),
  );
}

export function organizerInformationKey(requestId: number) {
  return ["admin", "organizer-information", requestId];
}

export function getOrganizerInformationReview(requestId: number): Promise<OrganizerInformationReview> {
  return call(api.GET("/api/admin/organizer-information-requests/{requestId}", { params: { path: { requestId } } }));
}

export async function provideOrganizerInformation(
  requestId: number,
  ground: NonNullable<OrganizerInformationReview["ground"]>,
): Promise<void> {
  await call(
    api.POST("/api/admin/organizer-information-requests/{requestId}/provision", { params: { path: { requestId } }, body: { ground } }),
  );
}

export async function rejectOrganizerInformation(requestId: number, reason: string): Promise<void> {
  await call(
    api.POST("/api/admin/organizer-information-requests/{requestId}/rejection", { params: { path: { requestId } }, body: { reason } }),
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

export function eventReportsKey(eventId: number) {
  return ["admin", "event-reports", eventId];
}

/** 기다리는 신고. 다른 관리자가 먼저 처리했으면 null */
export async function getEventReports(eventId: number): Promise<EventReports | null> {
  try {
    return await call(api.GET("/api/admin/events/{eventId}/reports", { params: { path: { eventId } } }));
  } catch (error) {
    if (error instanceof ApiError && error.code === "EVENT_REPORT_NOT_FOUND") {
      return null;
    }
    throw error;
  }
}

export async function closeEventReports(eventId: number, result: Schemas["CloseEventReportsRequest"]["result"]): Promise<void> {
  await call(api.POST("/api/admin/events/{eventId}/reports/closing", { params: { path: { eventId } }, body: { result } }));
}

export async function requestCorrection(eventId: number, correction: Schemas["EventCorrectionRequestRequest"]): Promise<void> {
  await call(api.POST("/api/admin/events/{eventId}/corrections", { params: { path: { eventId } }, body: correction }));
}

export async function takeDownPage(eventId: number, reason: string): Promise<void> {
  await call(api.POST("/api/admin/events/{eventId}/page/takedown", { params: { path: { eventId } }, body: { reason } }));
}

export function getDelayImpact(eventId: number, sessionId: number): Promise<DelayImpact> {
  return call(api.GET("/api/admin/events/{eventId}/sessions/{sessionId}/delay", { params: { path: { eventId, sessionId } } }));
}

export function handleDelay(eventId: number, sessionId: number, actualStart: string): Promise<Schemas["DelayRefundResponse"]> {
  return call(
    api.POST("/api/admin/events/{eventId}/sessions/{sessionId}/delay", { params: { path: { eventId, sessionId } }, body: { actualStart } }),
  );
}

export function getPerformerChange(eventId: number, sessionId: number): Promise<PerformerChange> {
  return call(api.GET("/api/admin/events/{eventId}/sessions/{sessionId}/performer-change", { params: { path: { eventId, sessionId } } }));
}

export async function announcePerformerChange(
  eventId: number,
  sessionId: number,
  change: Schemas["AnnouncePerformerChangeRequest"],
): Promise<void> {
  await call(
    api.POST("/api/admin/events/{eventId}/sessions/{sessionId}/performer-change", {
      params: { path: { eventId, sessionId } },
      body: change,
    }),
  );
}

export function eventCorrectionKey(correctionId: number) {
  return ["admin", "event-correction", correctionId];
}

export function getEventCorrection(correctionId: number): Promise<EventCorrection> {
  return call(api.GET("/api/admin/event-corrections/{correctionId}", { params: { path: { correctionId } } }));
}

export async function confirmCorrection(correctionId: number): Promise<void> {
  await call(api.POST("/api/admin/event-corrections/{correctionId}/confirmation", { params: { path: { correctionId } } }));
}

export async function requestCorrectionAgain(correctionId: number, content: string): Promise<void> {
  await call(
    api.POST("/api/admin/event-corrections/{correctionId}/request-again", { params: { path: { correctionId } }, body: { content } }),
  );
}

export function cancellationInquiryKey(inquiryId: number) {
  return ["admin", "cancellation-inquiry", inquiryId];
}

export function getCancellationInquiry(inquiryId: number): Promise<CancellationInquiry> {
  return call(api.GET("/api/admin/cancellation-inquiries/{inquiryId}", { params: { path: { inquiryId } } }));
}

export async function cancelOnBehalf(inquiryId: number, cancellation: Schemas["CancelTicketsRequest"]): Promise<void> {
  await call(
    api.POST("/api/admin/cancellation-inquiries/{inquiryId}/cancellation", { params: { path: { inquiryId } }, body: cancellation }),
  );
}

export async function rejectCancellationInquiry(inquiryId: number, reason: string): Promise<void> {
  await call(api.POST("/api/admin/cancellation-inquiries/{inquiryId}/rejection", { params: { path: { inquiryId } }, body: { reason } }));
}

export async function logOutAdmin(): Promise<void> {
  await call(api.POST("/api/auth/admin/logout"));
}
