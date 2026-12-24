import { Suspense } from "react";
import { QrReissueScreen } from "@/features/ticket/QrReissueScreen";
import { Loading } from "@/shared/layout/QueryView";

/** QR 재발행 신청 */
export default function QrReissuePage({ params }: PageProps<"/bookings/[bookingId]/reissue">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ bookingId }) => (
        <QrReissueScreen bookingId={Number(bookingId)} />
      ))}
    </Suspense>
  );
}
