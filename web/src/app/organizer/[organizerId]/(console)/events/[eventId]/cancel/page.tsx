import type { Metadata } from "next";
import { Suspense } from "react";
import { EventCancelScreen } from "@/features/event-change/EventCancelScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 취소" };

export default function CancelEventPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/cancel">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId) };
        return <EventCancelScreen path={path} />;
      })}
    </Suspense>
  );
}
