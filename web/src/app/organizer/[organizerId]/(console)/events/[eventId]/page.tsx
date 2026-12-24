import type { Metadata } from "next";
import { Suspense } from "react";
import { BookingStatusTab } from "@/features/event-console/BookingStatusTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "예매 현황" };

export default function EventBookingStatusPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <BookingStatusTab event={{ organizerId: Number(organizerId), eventId: Number(eventId) }} />
      ))}
    </Suspense>
  );
}
