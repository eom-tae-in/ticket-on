import type { Metadata } from "next";
import { Suspense } from "react";
import { InterruptionScreen } from "@/features/event-change/InterruptionScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "공연 중단" };

export default function InterruptionPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/sessions/[sessionId]/interruption">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, sessionId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId), sessionId: Number(sessionId) };
        return <InterruptionScreen path={path} />;
      })}
    </Suspense>
  );
}
