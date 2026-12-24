import type { Metadata } from "next";
import { Suspense } from "react";
import { OrganizerSettings } from "@/features/organizer/OrganizerSettings";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "주최자 정보 · 정산 계좌" };

export default function OrganizerSettingsPage({ params }: PageProps<"/organizer/[organizerId]/settings">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <OrganizerSettings organizerId={Number(organizerId)} />
      ))}
    </Suspense>
  );
}
