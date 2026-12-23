import type { Metadata } from "next";
import { Suspense } from "react";
import { EventSetup } from "@/features/event-setup/EventSetup";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 만들기 · 입구·검표" };

export default function CheckinSetupPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/setup/checkin">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EventSetup organizerId={organizerId} eventId={eventId} step="ENTRANCES_AND_CHECKIN_ACCOUNTS" />
      ))}
    </Suspense>
  );
}
