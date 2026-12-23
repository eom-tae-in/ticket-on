import type { Metadata } from "next";
import { Suspense } from "react";
import { EventSetup } from "@/features/event-setup/EventSetup";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 만들기 · 판매 설정" };

export default function SalesSetupPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/setup/sales">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EventSetup organizerId={organizerId} eventId={eventId} step="BOOKING_SETTINGS" />
      ))}
    </Suspense>
  );
}
