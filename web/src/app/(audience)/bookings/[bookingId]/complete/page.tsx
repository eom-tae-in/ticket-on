import { Suspense } from "react";
import { BookingComplete } from "@/features/booking/BookingComplete";
import { Loading } from "@/shared/layout/QueryView";

/** 예매 완료 */
export default function BookingCompletePage({ params }: PageProps<"/bookings/[bookingId]/complete">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ bookingId }) => (
        <BookingComplete bookingId={Number(bookingId)} />
      ))}
    </Suspense>
  );
}
