import type { Metadata } from "next";
import { Suspense } from "react";
import { InvitationListScreen } from "@/features/invitation/InvitationListScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "관계자석 · 초대권" };

export default function InvitationsPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/invitations">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <InvitationListScreen organizerId={organizerId} eventId={eventId} />
      ))}
    </Suspense>
  );
}
