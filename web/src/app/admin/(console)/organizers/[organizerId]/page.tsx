import type { Metadata } from "next";
import { Suspense } from "react";
import { OrganizerDossier } from "@/features/admin-directory/OrganizerDossier";
import { Loading } from "@/shared/layout/QueryView";

export const metadata: Metadata = { title: "주최자 상세" };

export default function OrganizerDossierPage({ params }: PageProps<"/admin/organizers/[organizerId]">) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <OrganizerDossier organizerId={Number(organizerId)} />
      ))}
    </Suspense>
  );
}
