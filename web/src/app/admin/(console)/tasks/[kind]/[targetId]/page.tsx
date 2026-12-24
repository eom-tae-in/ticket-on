import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { ApplicationReview } from "@/features/admin-review/ApplicationReview";
import { CancellationInquiryReview } from "@/features/admin-review/CancellationInquiryReview";
import { ChangeConfirmation } from "@/features/admin-review/ChangeConfirmation";
import { EventChangeReview } from "@/features/admin-review/EventChangeReview";
import { EventCorrectionReview } from "@/features/admin-review/EventCorrectionReview";
import { EventReportReview } from "@/features/admin-review/EventReportReview";
import { ForceMajeureReview } from "@/features/admin-review/ForceMajeureReview";
import { OrganizerChangeReview } from "@/features/admin-review/OrganizerChangeReview";
import { OrganizerInformationReview } from "@/features/admin-review/OrganizerInformationReview";
import { OwnershipClaimReview } from "@/features/admin-review/OwnershipClaimReview";
import { QrReissueReview } from "@/features/admin-review/QrReissueReview";
import { ReceivableReview } from "@/features/admin-review/ReceivableReview";
import type { TaskName } from "@/features/admin-review/taskNames";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "처리" };

export default function TaskPage({ params }: PageProps<"/admin/tasks/[kind]/[targetId]">) {
  return <Suspense fallback={<Loading />}>{params.then(({ kind, targetId }) => reviewOf(kind as TaskName, Number(targetId)))}</Suspense>;
}

function reviewOf(task: TaskName, targetId: number) {
  switch (task) {
    case "organizer-application":
      return <ApplicationReview applicationId={targetId} />;
    case "ownership-claim":
      return <OwnershipClaimReview claimId={targetId} />;
    case "organizer-change":
      return <OrganizerChangeReview requestId={targetId} />;
    case "qr-reissue":
      return <QrReissueReview requestId={targetId} />;
    case "cancellation-inquiry":
      return <CancellationInquiryReview inquiryId={targetId} />;
    case "force-majeure":
      return <ForceMajeureReview cancellationId={targetId} />;
    case "event-change":
      return <EventChangeReview requestId={targetId} />;
    case "event-report":
      return <EventReportReview eventId={targetId} />;
    case "event-correction":
      return <EventCorrectionReview correctionId={targetId} />;
    case "organizer-information":
      return <OrganizerInformationReview requestId={targetId} />;
    case "receivable":
      return <ReceivableReview receivableId={targetId} />;
    case "organizer-name-change":
    case "ownership-change":
      return <ChangeConfirmation kind={task} changeId={targetId} />;
    default:
      return notFound();
  }
}
