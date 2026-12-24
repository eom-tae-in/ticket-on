import type { Metadata } from "next";
import { Suspense } from "react";
import { DelayScreen } from "@/features/event-change/DelayScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "공연 지연 처리" };

export default function DelayPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/sessions/[sessionId]/delay">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, sessionId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId), sessionId: Number(sessionId) };
        return <DelayScreen path={path} />;
      })}
    </Suspense>
  );
}
