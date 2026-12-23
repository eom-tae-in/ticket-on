import { Suspense } from "react";
import { loadBookingStep } from "@/features/booking/loadBooking";
import { SeatSelectionScreen } from "@/features/booking/SeatSelectionScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 좌석 선택 */
export default function SeatsPage({ params, searchParams }: PageProps<"/events/[eventId]/booking/seats">) {
  return (
    <Suspense fallback={<Loading />}>
      {Promise.all([params, searchParams]).then(async ([{ eventId }, values]) => (
        <SeatSelectionScreen {...await loadBookingStep(eventId, "seats", values)} />
      ))}
    </Suspense>
  );
}
