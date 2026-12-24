import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { ApplicationReview } from "@/features/admin-review/ApplicationReview";
import { EventChangeReview } from "@/features/admin-review/EventChangeReview";
import { ForceMajeureReview } from "@/features/admin-review/ForceMajeureReview";
import { QrReissueReview } from "@/features/admin-review/QrReissueReview";
import { EVENT_CHANGE_TASK, FORCE_MAJEURE_TASK, ORGANIZER_APPLICATION_TASK, QR_REISSUE_TASK } from "@/features/admin-review/workKinds";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "처리" };

export default function TaskPage({ params }: PageProps<"/admin/tasks/[kind]/[targetId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ kind, targetId }) => {
        switch (kind) {
          case ORGANIZER_APPLICATION_TASK:
            return <ApplicationReview applicationId={Number(targetId)} />;
          case QR_REISSUE_TASK:
            return <QrReissueReview requestId={Number(targetId)} />;
          case FORCE_MAJEURE_TASK:
            return <ForceMajeureReview cancellationId={Number(targetId)} />;
          case EVENT_CHANGE_TASK:
            return <EventChangeReview requestId={Number(targetId)} />;
          default:
            notFound();
        }
      })}
    </Suspense>
  );
}
