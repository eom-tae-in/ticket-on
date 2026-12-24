import type { Metadata } from "next";
import { Suspense } from "react";
import { ReportPage } from "@/features/event/ReportPage";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "신고하기", robots: { index: false } };

export default function EventReportPage({ params }: PageProps<"/events/[eventId]/report">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ eventId }) => (
        <ReportPage publicAddress={eventId} />
      ))}
    </Suspense>
  );
}
