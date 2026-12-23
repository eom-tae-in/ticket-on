import type { Metadata } from "next";
import { Suspense } from "react";
import { EventSetup } from "@/features/event-setup/EventSetup";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "행사 만들기 · 기본 정보" };

export default function BasicSetupPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/setup/basic">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <EventSetup organizerId={organizerId} eventId={eventId} step="BASIC_INFORMATION" />
      ))}
    </Suspense>
  );
}
