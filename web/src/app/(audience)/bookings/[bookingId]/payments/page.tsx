import { Suspense } from "react";
import { PaymentHistoryScreen } from "@/features/ticket/PaymentHistoryScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 결제·환불 내역 */
export default function PaymentHistoryPage({ params }: PageProps<"/bookings/[bookingId]/payments">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ bookingId }) => (
        <PaymentHistoryScreen bookingId={Number(bookingId)} />
      ))}
    </Suspense>
  );
}
