import type { Metadata } from "next";
import { Suspense } from "react";
import { InvitationIssueScreen } from "@/features/invitation/InvitationIssueScreen";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "초대권 발권" };

export default function IssueInvitationsPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/invitations/new">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <InvitationIssueScreen organizerId={organizerId} eventId={eventId} />
      ))}
    </Suspense>
  );
}
