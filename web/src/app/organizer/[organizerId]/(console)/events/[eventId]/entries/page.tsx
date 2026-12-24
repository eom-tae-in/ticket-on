import type { Metadata } from "next";
import { Suspense } from "react";
import { EntryStatusTab } from "@/features/event-console/EntryStatusTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "입장 현황" };

export default function EventEntriesPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/entries">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EntryStatusTab event={{ organizerId: Number(organizerId), eventId: Number(eventId) }} />
      ))}
    </Suspense>
  );
}
