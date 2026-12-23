import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { ApplicationReview } from "@/features/admin-review/ApplicationReview";
import { ORGANIZER_APPLICATION_TASK } from "@/features/admin-review/workKinds";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "주최자 신청 심사" };

export default function TaskPage({ params }: PageProps<"/admin/tasks/[kind]/[targetId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ kind, targetId }) =>
        kind === ORGANIZER_APPLICATION_TASK ? <ApplicationReview applicationId={Number(targetId)} /> : notFound(),
      )}
    </Suspense>
  );
}
