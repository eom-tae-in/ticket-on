import type { Metadata } from "next";
import { Suspense } from "react";
import { CheckinTab } from "@/features/event-console/CheckinTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "검표" };

export default function EventCheckinPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/checkin">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <CheckinTab event={{ organizerId: Number(organizerId), eventId: Number(eventId) }} />
      ))}
    </Suspense>
  );
}
