import { Suspense } from "react";
import { loadBookableEvent } from "@/features/booking/loadBooking";
import { SessionSelectionScreen } from "@/features/booking/SessionSelectionScreen";
import { eventBookingHref } from "@/shared/event/eventPages";
import { Loading } from "@/shared/layout/QueryView";

/** 회차 선택 */
export default function BookingPage({ params }: PageProps<"/events/[eventId]/booking">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(async ({ eventId }) => (
        <SessionSelectionScreen event={await loadBookableEvent(eventId, eventBookingHref(eventId))} />
      ))}
    </Suspense>
  );
}
