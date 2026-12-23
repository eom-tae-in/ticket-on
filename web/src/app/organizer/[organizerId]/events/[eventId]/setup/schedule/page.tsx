import type { Metadata } from "next";
import { Suspense } from "react";
import { EventSetup } from "@/features/event-setup/EventSetup";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 만들기 · 회차" };

export default function ScheduleSetupPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/setup/schedule">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EventSetup organizerId={organizerId} eventId={eventId} step="SCHEDULE" />
      ))}
    </Suspense>
  );
}
