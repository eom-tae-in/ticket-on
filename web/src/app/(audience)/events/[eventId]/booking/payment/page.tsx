import { Suspense } from "react";
import { loadBookingStep } from "@/features/booking/loadBooking";
import { PaymentReturned } from "@/features/booking/PaymentReturned";
import { paymentHrefWithoutResult, paymentReturnOf } from "@/features/booking/paymentReturn";
import { PaymentScreen } from "@/features/booking/PaymentScreen";
import { tossConfig } from "@/features/booking/tossConfig";
import { eventBookingHref } from "@/shared/event/eventPages";
import { Loading } from "@/shared/layout/QueryView";

/** 결제. 결제창에서 돌아온 주소면 결과부터 처리한다 — 그사이 판매가 끝났어도 낸 돈은 확정해야 하므로 행사를 확인하지 않는다 */
export default function PaymentPage({ params, searchParams }: PageProps<"/events/[eventId]/booking/payment">) {
  return (
    <Suspense fallback={<Loading />}>
      {Promise.all([params, searchParams]).then(async ([{ eventId }, values]) => {
        const returned = paymentReturnOf(values);
        return returned ? (
          <PaymentReturned reselectHref={eventBookingHref(eventId)} returned={returned} paymentHref={paymentHrefWithoutResult(`${eventBookingHref(eventId)}/payment`, values)} />
        ) : (
          <PaymentScreen {...await loadBookingStep(eventId, "payment", values)} toss={tossConfig()} />
        );
      })}
    </Suspense>
  );
}
