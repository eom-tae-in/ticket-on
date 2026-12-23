import type { Metadata } from "next";
import { Suspense } from "react";
import { EventList } from "@/features/event-setup/EventList";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "내 행사" };

export default function EventsPage({ params }: PageProps<"/organizer/[organizerId]/events">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <EventList organizerId={organizerId} />
      ))}
    </Suspense>
  );
}
