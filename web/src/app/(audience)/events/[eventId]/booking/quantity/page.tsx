import { Suspense } from "react";
import { loadBookingStep } from "@/features/booking/loadBooking";
import { QuantityScreen } from "@/features/booking/QuantityScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 매수 선택 */
export default function QuantityPage({ params, searchParams }: PageProps<"/events/[eventId]/booking/quantity">) {
  return (
    <Suspense fallback={<Loading />}>
      {Promise.all([params, searchParams]).then(async ([{ eventId }, values]) => (
        <QuantityScreen {...await loadBookingStep(eventId, "quantity", values)} />
      ))}
    </Suspense>
  );
}
