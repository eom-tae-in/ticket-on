import type { Metadata } from "next";
import { Suspense } from "react";
import { StaffSeatsScreen } from "@/features/event-setup/StaffSeatsScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "관계자석 정하기" };

export default function StaffSeatsPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/invitations/staff-seats">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <StaffSeatsScreen organizerId={organizerId} eventId={eventId} />
      ))}
    </Suspense>
  );
}
