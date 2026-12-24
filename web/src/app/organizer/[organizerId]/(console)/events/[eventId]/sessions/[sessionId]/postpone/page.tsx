import type { Metadata } from "next";
import { Suspense } from "react";
import { PostponeScreen } from "@/features/event-change/PostponeScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "연기 신청" };

export default function PostponePage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/sessions/[sessionId]/postpone">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, sessionId }) => {
        const path = { organizerId: Number(organizerId), eventId: Number(eventId), sessionId: Number(sessionId) };
        return <PostponeScreen path={path} />;
      })}
    </Suspense>
  );
}
