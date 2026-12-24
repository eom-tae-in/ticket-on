import type { Metadata } from "next";
import { Suspense } from "react";
import { SessionCancelDialog } from "@/features/event-change/SessionCancelDialog";
import { BookingStatusTab } from "@/features/event-console/BookingStatusTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "회차 취소" };

export default function CancelSessionPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/sessions/[sessionId]/cancel">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, sessionId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId), sessionId: Number(sessionId) };
        return (
          <>
            <BookingStatusTab event={path} />
            <SessionCancelDialog path={path} />
          </>
        );
      })}
    </Suspense>
  );
}
