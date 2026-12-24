import type { Metadata } from "next";
import { Suspense } from "react";
import { VenueChangeScreen } from "@/features/event-change/VenueChangeScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "장소 변경 신청" };

export default function VenueChangePage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/venue-change">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId) };
        return <VenueChangeScreen path={path} />;
      })}
    </Suspense>
  );
}
