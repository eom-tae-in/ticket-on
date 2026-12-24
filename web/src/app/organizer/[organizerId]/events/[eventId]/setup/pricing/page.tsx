import type { Metadata } from "next";
import { Suspense } from "react";
import { EventSetup } from "@/features/event-setup/EventSetup";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 만들기 · 가격·할인" };

export default function PricingSetupPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/setup/pricing">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EventSetup organizerId={organizerId} eventId={eventId} step="PRICING" />
      ))}
    </Suspense>
  );
}
