import { Suspense } from "react";
import { ChangeConfirmScreen } from "@/features/booking/ChangeConfirmScreen";
import { ChangeStartScreen } from "@/features/booking/ChangeStartScreen";
import { loadBookingChange } from "@/features/booking/loadBooking";
import { PaymentReturned } from "@/features/booking/PaymentReturned";
import { paymentHrefWithoutResult, paymentReturnOf } from "@/features/booking/paymentReturn";
import { tossConfig } from "@/features/booking/tossConfig";
import { Loading } from "@/shared/layout/QueryView";
import { bookingChangeHref } from "@/shared/navigation/bookingPages";

/** 좌석 · 회차 변경. 바꿀 티켓과 새 회차가 주소에 있으면 계산을 확인하는 단계다. 결제창에서 돌아온 주소면 결과부터 처리한다 */
export default function BookingChangePage({ params, searchParams }: PageProps<"/bookings/[bookingId]/change">) {
  return (
    <Suspense fallback={<Loading />}>
      {Promise.all([params, searchParams]).then(async ([{ bookingId }, values]) => {
        const startHref = bookingChangeHref(Number(bookingId));
        const returned = paymentReturnOf(values);
        if (returned) {
          return <PaymentReturned reselectHref={startHref} returned={returned} paymentHref={paymentHrefWithoutResult(startHref, values)} />;
        }
        const { form, event, target } = await loadBookingChange(bookingId, values);
        return target ? <ChangeConfirmScreen event={event} target={target} toss={tossConfig()} /> : <ChangeStartScreen form={form} event={event} />;
      })}
    </Suspense>
  );
}
