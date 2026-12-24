import type { Metadata } from "next";
import { Suspense } from "react";
import { PerformerChangeDialog } from "@/features/event-change/PerformerChangeDialog";
import { BookingStatusTab } from "@/features/event-console/BookingStatusTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "출연자 변경 알림" };

export default function PerformerChangePage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/sessions/[sessionId]/performer-change">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, sessionId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId), sessionId: Number(sessionId) };
        return (
          <>
            <BookingStatusTab event={path} />
            <PerformerChangeDialog path={path} />
          </>
        );
      })}
    </Suspense>
  );
}
