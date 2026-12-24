import type { Metadata } from "next";
import { Suspense } from "react";
import { NewFloorPlanEditor } from "@/features/event-setup/NewFloorPlanEditor";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "새 배치도" };

export default function NewFloorPlanPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/venue-change/seat-map/[draftEventId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId, draftEventId }) => (
        <NewFloorPlanEditor path={{ organizerId: Number(organizerId), eventId: Number(eventId) }} draftEventId={Number(draftEventId)} />
      ))}
    </Suspense>
  );
}
