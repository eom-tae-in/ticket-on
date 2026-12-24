import { Suspense } from "react";
import { CancellationScreen } from "@/features/ticket/CancellationScreen";
import { Loading } from "@/shared/layout/QueryView";

/** 예매 취소 */
export default function CancellationPage({ params }: PageProps<"/tickets/events/[eventId]/cancel">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ eventId }) => (
        <CancellationScreen publicAddress={eventId} />
      ))}
    </Suspense>
  );
}
