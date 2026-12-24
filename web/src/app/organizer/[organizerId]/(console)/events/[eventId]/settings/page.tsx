import type { Metadata } from "next";
import { Suspense } from "react";
import { SettingsTab } from "@/features/event-setup/SettingsTab";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "설정" };

export default function EventSettingsPage({ params }: PageProps<"/organizer/[organizerId]/events/[eventId]/settings">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId, eventId }) => (
        <SettingsTab event={{ organizerId: Number(organizerId), eventId: Number(eventId) }} />
      ))}
    </Suspense>
  );
}
