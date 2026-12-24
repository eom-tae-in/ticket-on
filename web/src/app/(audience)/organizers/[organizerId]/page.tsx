import type { Metadata } from "next";
import { Suspense } from "react";
import { OrganizerPage, organizerMetadata } from "@/features/organizer-page/OrganizerPage";
import { Loading } from "@/shared/layout/QueryView";

type Props = PageProps<"/organizers/[organizerId]">;

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  return organizerMetadata((await params).organizerId);
}

/** 주최자 페이지 */
export default function Page({ params }: Props) {
  return (
    <Suspense fallback={<Loading />}>
      {params.then(({ organizerId }) => (
        <OrganizerPage organizerId={organizerId} />
      ))}
    </Suspense>
  );
}
